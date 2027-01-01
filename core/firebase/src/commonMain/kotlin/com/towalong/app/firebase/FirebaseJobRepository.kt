package com.towalong.app.firebase

import com.towalong.app.data.JobRepository
import com.towalong.app.data.Telemetry
import com.towalong.app.data.expiring
import com.towalong.app.model.AppError
import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripMatch
import com.towalong.app.model.distanceKmTo
import com.towalong.app.model.townOrName
import kotlin.math.round
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen

/** The stored states of a job that isn't over. One that has only run out of time is still stored as one of them. */
internal val CURRENT_STATES = JobStatus.entries.filterNot { it.isFinished }.map { it.name }

/** The job as a truck sees it before accepting: the towns but not the addresses, and where to a kilometre. */
private fun Job.withAddressesHidden(): Job =
    copy(request = request.copy(pickup = request.pickup.townOnly(), dropoff = request.dropoff.townOnly()))

/** A place saved before towns were has none, and shows as hidden. */
private fun Place.townOnly() = Place(city, LatLng(round(location.lat * 100) / 100, round(location.lng * 100) / 100), city)

private const val CONTACT_TRIES = 5
private val CONTACT_RETRY = 1.seconds

/**
 * `jobs/{id}`, and each side's name and phone in `jobs/{id}/contacts/{customer|provider}`, which the other
 * side may read only once a truck has the job. Each truck's quote is in `jobs/{id}/quotes/{truck}`. Who may
 * change what, and from which state, is enforced by firestore.rules, so a job cannot be given to two trucks.
 */
@OptIn(ExperimentalCoroutinesApi::class, ExperimentalUuidApi::class)
internal class FirebaseJobRepository(
    private val auth: AuthSdk,
    private val documents: DocumentSdk,
    private val files: FileSdk,
    private val telemetry: Telemetry,
    private val clock: Clock,
) : JobRepository {

    private fun userId(): String = auth.currentUserId ?: throw FirebaseFailure(AppError.NotAllowed)
    private fun path(id: String) = "jobs/$id"
    private fun contact(id: String, side: String) = "jobs/$id/contacts/$side"
    private fun truck(id: String) = "jobs/$id/tracking/truck"
    private fun quote(id: String, provider: String) = "jobs/$id/quotes/$provider"

    // Only what isn't over: the rest is read by date, in observeHistory, rather than all of it every time.
    override fun observeMyJobs(): Flow<Outcome<List<Job>>> = signedIn { uid ->
        fun where(field: String) = documents.observeWhere("jobs", mapOf(field to uid), among = "status" to CURRENT_STATES)
        combine(where("customerId"), where("providerId"), where("offeredTo")) { asked, taken, offered ->
            (asked + taken + offered).map { (id, data) -> jobOf(id, data) }.sortedByDescending { it.createdAt }
        }.expiring(clock).flatMapLatest { jobs ->
            if (jobs.isEmpty()) flowOf(emptyList()) else combine(jobs.map { withContact(it, uid) }) { it.toList() }
        }
    }

    override fun observeHistory(from: Instant, until: Instant): Flow<Outcome<List<Job>>> = signedIn { uid ->
        val asked = Between("createdAt", from.toEpochMilliseconds(), until.toEpochMilliseconds())
        fun where(field: String) = documents.observeWhere("jobs", mapOf(field to uid), between = asked)
        combine(where("customerId"), where("providerId")) { mine, taken ->
            (mine + taken).map { (id, data) -> jobOf(id, data) }.sortedByDescending { it.createdAt }
        }.expiring(clock).map { jobs -> jobs.filter { it.status.isFinished } }
    }

    override fun observeJob(jobId: String): Flow<Outcome<Job?>> = signedIn { uid ->
        documents.observe(path(jobId))
            .map { data -> listOfNotNull(data?.let { jobOf(jobId, it) }) }
            .expiring(clock)
            .flatMapLatest { found -> found.firstOrNull()?.let { withContact(it, uid) } ?: flowOf(null) }
    }

    override fun observeRepeatOf(jobId: String): Flow<Outcome<Job?>> = signedIn { uid ->
        documents.observeWhere("jobs", mapOf("customerId" to uid, "repeatOf" to jobId))
            .map { found -> found.map { (id, data) -> jobOf(id, data) } }
            .expiring(clock)
            .map { jobs -> jobs.maxByOrNull { it.createdAt } }
    }

    private fun withContact(job: Job, me: String): Flow<Job> {
        // Booked, perhaps, but not yet accepted: only the customer sees the addresses until then.
        if (job.providerId == null) return flowOf(if (job.customerId == me) job else job.withAddressesHidden())
        // The customer's name and number are apart, because a rule can't hide one field of a document.
        val other = when {
            job.customerId == me -> "provider"
            job.status.sharesCustomerPhone -> "customer"
            else -> "customerName"
        }
        return documents.observe(contact(job.id, other))
            // The job is still worth showing while its contact is on the way, or if it can't be had.
            // Refused for a moment when this phone has moved the job on before the server has.
            .retryWhen { _, attempt -> (attempt < CONTACT_TRIES).also { if (it) delay(CONTACT_RETRY) } }
            .catch { emit(null) }
            .onStart { emit(null) }
            .map { job.copy(contactName = it?.get("name") as? String, contactPhone = it?.get("phone") as? String) }
    }

    override fun observeNearbyJobs(): Flow<Outcome<List<Job>>> = signedIn { uid ->
        documents.observe("companies/$uid")
            .map { profileOf(uid, null, it).provider }
            .distinctUntilChanged()
            .flatMapLatest { openNear(it, uid) }
    }

    private fun openNear(provider: ProviderDetails?, me: String): Flow<List<Job>> {
        val at = provider?.availableAt
        if (at == null || provider.status != ProviderStatus.APPROVED) return flowOf(emptyList())
        val unclaimed = mapOf("status" to JobStatus.OPEN.name, "offeredTo" to "")
        val taken = documents.observeWhere("jobs", mapOf("providerId" to me), among = "status" to CURRENT_STATES)
        return combine(documents.observeWhere("jobs", unclaimed), taken) { found, mine ->
            // Nothing is offered to a truck that is switched off or has a job to do.
            val free = provider.availability(me, mine.map { (id, data) -> jobOf(id, data) })
            if (free != Availability.AVAILABLE) return@combine emptyList()
            found.map { (id, data) -> jobOf(id, data) }
                .filter { job ->
                    job.customerId != me && job.declinedBy != me && provider.truck.canCarry(job.request.vehicles) &&
                        job.request.pickup.location.distanceKmTo(at.location) <= provider.availableRadiusKm
                }
                .sortedByDescending { it.createdAt }
        }.expiring(clock).map { jobs -> jobs.filter { it.status == JobStatus.OPEN }.map { it.withAddressesHidden() } }
    }

    override suspend fun request(request: TowRequest, match: TripMatch?, photos: List<List<DocumentFile>>): Outcome<Job> {
        if (request.pickup == request.dropoff) {
            return Outcome.Failure(AppError.Invalid(Problem.SAME_PICKUP))
        }
        if (photos.size > request.vehicles.size || photos.any { it.size > TowRequest.MAX_PHOTOS }) {
            return Outcome.Failure(AppError.Invalid(Problem.TOO_MANY_PHOTOS))
        }
        photos.flatten().firstNotNullOfOrNull { it.photoProblem }?.let { return Outcome.Failure(AppError.Invalid(it)) }
        return telemetry.attempt(UPLOADING) {
            val uid = userId()
            val id = Uuid.random().toString()
            // The pictures first, so no truck sees a request whose pictures are still on their way.
            val paths = photos.mapIndexed { vehicle, pictures ->
                pictures.mapIndexed { index, photo ->
                    "jobs/$uid/$id/${Job.photoName(vehicle, index)}".also { files.upload(it, photo.bytes, photo.contentType!!) }
                }
            }
            val job = Job(
                id = id,
                customerId = uid,
                request = request,
                status = JobStatus.OPEN,
                createdAt = clock.now(),
                offeredTo = match?.trip?.providerId,
                tripId = match?.trip?.id,
                photos = paths,
            )
            val user = documents.get("users/$uid")
            documents.write(
                listOf(
                    Write.Set(path(job.id), jobFields(job)),
                    Write.Set(contact(job.id, "customer"), mapOf("name" to user?.get("name"), "phone" to user?.get("phone"))),
                    Write.Set(contact(job.id, "customerName"), mapOf("name" to user?.get("name"))),
                ),
            )
            telemetry.event("job_requested", mapOf("booked" to (match != null).toString()))
            job
        }
    }

    override suspend fun quote(jobId: String, priceCad: Int, note: String): Outcome<Unit> {
        if (priceCad !in Quote.PRICE_CAD) return Outcome.Failure(AppError.Invalid(Problem.PRICE_OUT_OF_RANGE))
        return change {
            val uid = userId()
            documents.set(
                quote(jobId, uid),
                mapOf(
                    "providerId" to uid,
                    "company" to documents.get("companies/$uid")?.get("businessName"),
                    "priceCad" to priceCad,
                    "note" to note.trim().take(Quote.MAX_NOTE),
                    "createdAt" to clock.now().toEpochMilliseconds(),
                ),
            )
            telemetry.event("job_quoted")
        }
    }

    override suspend fun withdrawQuote(jobId: String): Outcome<Unit> = change { documents.delete(quote(jobId, userId())) }

    override fun observeMyQuote(jobId: String): Flow<Outcome<Quote?>> = signedIn { uid ->
        documents.observe(quote(jobId, uid)).map { found -> found?.let(::quoteOf) }
    }

    override fun observeQuotes(jobId: String): Flow<Outcome<List<Quote>>> = signedIn {
        documents.observeWhere("jobs/$jobId/quotes").map { found -> found.values.map(::quoteOf).sortedBy { it.priceCad } }
    }

    // The truck's name and number are added by a function, and its listing taken down by another.
    override suspend fun acceptQuote(jobId: String, quote: Quote): Outcome<Unit> = change {
        documents.update(
            path(jobId),
            mapOf(
                "status" to JobStatus.ACCEPTED.name,
                "providerId" to quote.providerId,
                "offeredTo" to "",
                "priceCad" to quote.priceCad,
            ),
        )
        telemetry.event("quote_accepted")
    }

    override suspend fun decline(jobId: String): Outcome<Unit> = change {
        val refusal = mapOf("status" to JobStatus.DECLINED.name, "offeredTo" to "", "tripId" to "", "declinedBy" to userId())
        documents.update(path(jobId), refusal)
    }

    override suspend fun sendToAnyTruck(jobId: String): Outcome<Unit> =
        update(jobId, mapOf("status" to JobStatus.OPEN.name, "offeredTo" to "", "tripId" to ""))

    override suspend fun advance(jobId: String, to: JobStatus): Outcome<Unit> = update(jobId, mapOf("status" to to.name))

    override suspend fun expire(jobId: String): Outcome<Unit> = update(jobId, mapOf("status" to JobStatus.EXPIRED.name))

    override fun observeTruck(jobId: String): Flow<LatLng?> = documents.observe(truck(jobId))
        .map { found ->
            val lat = (found?.get("lat") as? Number)?.toDouble()
            val lng = (found?.get("lng") as? Number)?.toDouble()
            if (lat != null && lng != null) LatLng(lat, lng) else null
        }
        // Refused for a moment while the job's new status is on its way to the server.
        .retryWhen { _, attempt -> (attempt < CONTACT_TRIES).also { if (it) delay(CONTACT_RETRY) } }
        .catch { emit(null) }

    override suspend fun shareTruck(jobId: String, at: LatLng): Outcome<Unit> =
        telemetry.attempt { documents.set(truck(jobId), mapOf("lat" to at.lat, "lng" to at.lng)) }

    override suspend fun deliver(jobId: String, photo: DocumentFile): Outcome<Unit> {
        photo.photoProblem?.let { return Outcome.Failure(AppError.Invalid(it)) }
        val outcome = telemetry.attempt(UPLOADING) {
            val uid = userId()
            val proof = "proof/$jobId/$uid"
            files.upload(proof, photo.bytes, photo.contentType!!)
            documents.update(path(jobId), mapOf("status" to JobStatus.DELIVERED.name, "deliveryPhoto" to proof))
        }
        if (outcome is Outcome.Success) lookFromDropoffOf(jobId)
        return if (outcome == Outcome.Failure(AppError.NotAllowed)) Outcome.Failure(AppError.Conflict) else outcome
    }

    /**
     * Having dropped a vehicle off, that is where the truck is, so jobs are offered from there. The delivery
     * stands whether or not this works.
     */
    private suspend fun lookFromDropoffOf(jobId: String) {
        telemetry.attempt {
            val dropoff = documents.get(path(jobId))?.let { jobOf(jobId, it).request.dropoff } ?: return@attempt
            documents.update(
                "companies/${userId()}",
                mapOf(
                    "availableName" to dropoff.townOrName,
                    "availableLat" to dropoff.location.lat,
                    "availableLng" to dropoff.location.lng,
                ),
            )
        }
    }

    override suspend fun photo(path: String): Outcome<ByteArray> = telemetry.attempt { files.download(path, DocumentFile.MAX_BYTES) }

    override suspend fun cancel(jobId: String): Outcome<Unit> = update(jobId, mapOf("status" to JobStatus.CANCELLED.name))

    override suspend fun rate(jobId: String, stars: Int): Outcome<Unit> =
        if (stars in 1..5) update(jobId, mapOf("rating" to stars)) else Outcome.Failure(AppError.Invalid(Problem.RATING_OUT_OF_RANGE))

    override fun observeRating(providerId: String): Flow<Rating> = documents.observe("$RATINGS/$providerId")
        .map(::ratingOf)
        // Shown as not rated yet, which is better than an error over a job.
        .catch { emit(Rating()) }
        .distinctUntilChanged()

    private suspend fun update(jobId: String, fields: Map<String, Any?>) = change { documents.update(path(jobId), fields) }

    /** A change the rules refuse means the job is no longer in the state the screen showed. */
    private suspend fun change(block: suspend () -> Unit): Outcome<Unit> {
        val outcome = telemetry.attempt { block() }
        return if (outcome == Outcome.Failure(AppError.NotAllowed)) Outcome.Failure(AppError.Conflict) else outcome
    }

    private fun <T> signedIn(watch: (String) -> Flow<T>): Flow<Outcome<T>> = auth.userId
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else watch(uid).outcomes(telemetry) }

    private companion object {
        /** Up to sixteen photos on a slow connection. */
        val UPLOADING = 5.minutes
    }
}
