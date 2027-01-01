package com.towalong.app.data.demo

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Router
import com.towalong.app.data.Session
import com.towalong.app.data.TownPlaces
import com.towalong.app.data.TripRepository
import com.towalong.app.data.expiring
import com.towalong.app.model.AppError
import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.Role
import com.towalong.app.model.RouteMatcher
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import com.towalong.app.model.distanceKmTo
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The whole product in memory, used in builds with no Firebase configuration and in tests. It seeds one
 * other provider and one waiting customer so both sides can be tried alone. Providers who apply here
 * are approved on the spot; the real backend waits for a person.
 */
class DemoBackend(private val clock: Clock = Clock.System, seed: Boolean = true, private val router: Router = TownPlaces) :
    AuthRepository,
    ProfileRepository,
    TripRepository,
    JobRepository {

    private data class Db(
        val userId: String? = null,
        val profile: Profile = Profile(ME, "", ""),
        val trips: List<Trip> = emptyList(),
        val jobs: List<Job> = emptyList(),
        val nextId: Int = 1,
        /** By job. */
        val quotes: Map<String, List<Quote>> = emptyMap(),
    )

    private val db = MutableStateFlow(if (seed) seeded() else Db())

    private fun seeded(): Db {
        val moncton = RoadNetwork.town("Moncton")
        val fredericton = RoadNetwork.town("Fredericton")
        return Db(
            trips = listOf(
                Trip(
                    id = "demo-trip", providerId = OTHER, providerName = "Hub City Towing (demo)",
                    origin = moncton, destination = fredericton, route = RoadNetwork.route(moncton, fredericton),
                    departure = clock.now(), truck = Truck(TruckType.FLATBED, 3500),
                    maxDetourKm = RouteMatcher.MAX_DETOUR_KM, priceCad = 180,
                ),
            ),
            jobs = listOf(
                Job(
                    id = "demo-job",
                    customerId = OTHER,
                    request = TowRequest(
                        moncton,
                        RoadNetwork.town("Salisbury"),
                        Vehicle("Mazda", "3", "Flat battery", VehicleClass.CAR, 1300, VehicleStatus.ROLLS),
                    ),
                    status = JobStatus.OPEN,
                    createdAt = clock.now(),
                ),
            ),
        )
    }

    override val session: Flow<Session> =
        db.map { if (it.userId == null) Session.SignedOut else Session.SignedIn(it.userId) }.distinctUntilChanged()

    private var codeSentTo: String? = null

    // Demo accounts are not stored: any number and any six digits get in.
    override suspend fun sendCode(phone: String): Outcome<Unit> {
        codeSentTo = phone
        return ok()
    }

    override suspend fun confirmCode(code: String): Outcome<Unit> {
        val phone = codeSentTo ?: return invalid(Problem.ASK_FOR_CODE)
        if (code.length != CODE_LENGTH) return invalid(Problem.CODE_LENGTH)
        db.update { it.copy(userId = ME, profile = it.profile.copy(phone = it.profile.phone.ifEmpty { phone })) }
        return ok()
    }

    override suspend fun signInWithGoogle(): Outcome<Unit> {
        db.update { it.copy(userId = ME) }
        return ok()
    }

    override suspend fun signOut(): Outcome<Unit> {
        db.update { it.copy(userId = null) }
        return ok()
    }

    override fun observeProfile(): Flow<Outcome<Profile>> = watch { it.profile }

    override suspend fun saveContact(name: String, phone: String, role: Role) = change { db ->
        db.copy(profile = db.profile.copy(name = name.trim(), phone = phone.trim(), role = db.profile.role ?: role))
    }

    override suspend fun applyAsProvider(businessName: String, truck: Truck, documents: Map<DocumentKind, DocumentFile>) =
        if (!documents.keys.containsAll(DocumentKind.entries)) {
            invalid(Problem.MISSING_DOCUMENTS)
        } else {
            change { db ->
                db.copy(
                    profile = db.profile.copy(
                        provider = ProviderDetails(businessName.trim(), truck, ProviderStatus.APPROVED, documents.keys),
                    ),
                )
            }
        }

    override suspend fun setTakingWork(taking: Boolean): Outcome<Unit> {
        val provider = approvedProvider() ?: return fail(AppError.NotAllowed)
        return change { db ->
            db.copy(
                profile = db.profile.copy(provider = provider.copy(takingWork = taking)),
                trips = if (taking) db.trips else db.trips.filterNot { it.providerId == db.me },
            )
        }
    }

    override suspend fun setTruck(truck: Truck): Outcome<Unit> {
        val provider = db.value.profile.provider ?: return fail(AppError.NotAllowed)
        return change { db ->
            db.copy(
                profile = db.profile.copy(provider = provider.copy(truck = truck)),
                trips = db.trips.map { if (it.providerId == db.me) it.copy(truck = truck) else it },
            )
        }
    }

    override suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit> {
        val provider = approvedProvider() ?: return fail(AppError.NotAllowed)
        return change {
            it.copy(profile = it.profile.copy(provider = provider.copy(availableAt = at, availableRadiusKm = radiusKm)))
        }
    }

    override fun observeMyTrips(): Flow<Outcome<List<Trip>>> = watch { db -> db.trips.filter { it.providerId == db.me } }

    override suspend fun post(draft: TripDraft): Outcome<Unit> {
        val provider = approvedProvider()?.takeIf { it.takingWork } ?: return fail(AppError.NotAllowed)
        if (draft.origin == draft.destination) return invalid(Problem.SAME_PLACES)
        if (db.value.jobs.any { it.keepsBusy(me) }) return invalid(Problem.BUSY)
        // A straight line would match the wrong people, so no road means no listing.
        val route = when (val found = router.route(draft.origin, draft.destination)) {
            is Outcome.Success -> found.value
            is Outcome.Failure -> return found
        }
        return change { db ->
            db.copy(
                // Setting off from somewhere says where the truck is, so jobs are offered around there.
                profile = db.profile.copy(provider = provider.copy(availableAt = draft.origin)),
                trips = db.trips.filterNot { it.providerId == db.me } + Trip(
                    id = "trip-${db.nextId}", providerId = db.me, providerName = provider.businessName,
                    origin = draft.origin, destination = draft.destination,
                    route = route, departure = clock.now(),
                    truck = provider.truck, maxDetourKm = RouteMatcher.MAX_DETOUR_KM, priceCad = draft.priceCad,
                ),
                nextId = db.nextId + 1,
            )
        }
    }

    override suspend fun withdraw(tripId: String): Outcome<Unit> = change { db ->
        db.copy(trips = db.trips.filterNot { it.id == tripId && it.providerId == db.me })
    }

    override fun observeMatches(request: TowRequest): Flow<Outcome<List<TripMatch>>> = db.map { db ->
        val trips = db.trips.filter { it.providerId != db.me }.map { it.copy(rating = db.ratingOf(it.providerId)) }
        Outcome.Success(RouteMatcher.rank(trips, request))
    }.distinctUntilChanged()

    override fun observeMyJobs(): Flow<Outcome<List<Job>>> = db.map { db ->
        db.jobs.filter { !it.status.isFinished && (it.customerId == db.me || it.providerId == db.me || it.offeredTo == db.me) }
            .sortedByDescending { it.createdAt }
            .map { it.withContact(db.me) }
    }.expiring(clock).map { Outcome.Success(it) }.distinctUntilChanged()

    override fun observeHistory(from: Instant, until: Instant): Flow<Outcome<List<Job>>> = db.map { db ->
        db.jobs.filter { (it.customerId == db.me || it.providerId == db.me) && it.createdAt >= from && it.createdAt < until }
            .sortedByDescending { it.createdAt }
            .map { it.withContact(db.me) }
    }.expiring(clock).map { jobs -> Outcome.Success(jobs.filter { it.status.isFinished }) }.distinctUntilChanged()

    override fun observeJob(jobId: String): Flow<Outcome<Job?>> = db.map { db ->
        db.jobs.filter { it.id == jobId && (it.customerId == db.me || it.providerId == db.me || it.offeredTo == db.me) }
            .map { it.withContact(db.me) }
    }.expiring(clock).map { Outcome.Success(it.firstOrNull()) }.distinctUntilChanged()

    override fun observeRepeatOf(jobId: String): Flow<Outcome<Job?>> = db.map { db ->
        db.jobs.filter { it.customerId == db.me && it.request.repeatOf == jobId }
    }.expiring(clock).map { jobs -> Outcome.Success(jobs.maxByOrNull { it.createdAt }) }.distinctUntilChanged()

    override fun observeNearbyJobs(): Flow<Outcome<List<Job>>> = db.map { db ->
        val provider = db.profile.provider
        val at = provider?.availableAt
        val free = provider?.availability(db.me, db.jobs) == Availability.AVAILABLE
        if (provider == null || at == null || !free) {
            emptyList()
        } else {
            db.jobs.filter { job ->
                job.status == JobStatus.OPEN && job.offeredTo == null && job.customerId != db.me && job.declinedBy != db.me &&
                    provider.truck.canCarry(job.request.vehicles) &&
                    job.request.pickup.location.distanceKmTo(at.location) <= provider.availableRadiusKm
            }
        }
    }.expiring(clock).map { jobs -> Outcome.Success(jobs.filter { it.status == JobStatus.OPEN }) }.distinctUntilChanged()

    private val pictures = mutableMapOf<String, ByteArray>()

    override suspend fun request(request: TowRequest, match: TripMatch?, photos: List<List<DocumentFile>>): Outcome<Job> {
        if (request.pickup == request.dropoff) return invalid(Problem.SAME_PICKUP)
        if (photos.any { it.size > TowRequest.MAX_PHOTOS }) return invalid(Problem.TOO_MANY_PHOTOS)
        photos.flatten().firstNotNullOfOrNull { it.photoProblem }?.let { return invalid(it) }
        var created: Job? = null
        db.update { db ->
            val job = Job(
                id = "job-${db.nextId}",
                customerId = db.me,
                request = request,
                status = JobStatus.OPEN,
                createdAt = clock.now(),
                offeredTo = match?.trip?.providerId,
                tripId = match?.trip?.id,
                photos = photos.mapIndexed { vehicle, files ->
                    files.indices.map { "jobs/${db.me}/job-${db.nextId}/${Job.photoName(vehicle, it)}" }
                },
            )
            created = job
            // The made-up truck quotes for whatever it is asked, or may be, so that a customer can be tried alone.
            val theirs = Quote(OTHER, "Hub City Towing (demo)", DEMO_PRICE, "", clock.now())
            db.copy(jobs = db.jobs + job, nextId = db.nextId + 1).withQuote(job.id, theirs)
        }
        val job = created!!
        job.photos.flatten().zip(photos.flatten()).forEach { (path, file) -> pictures[path] = file.bytes }
        return Outcome.Success(job)
    }

    /** The made-up customer takes the first quote there is, so that a truck can be tried alone. */
    override suspend fun quote(jobId: String, priceCad: Int, note: String): Outcome<Unit> {
        if (priceCad !in Quote.PRICE_CAD) return invalid(Problem.PRICE_OUT_OF_RANGE)
        val provider = approvedProvider() ?: return fail(AppError.NotAllowed)
        val job = db.value.jobs.firstOrNull { it.id == jobId }
        if (job == null || !job.isOpenTo(me)) return fail(AppError.Conflict)
        val quote = Quote(me, provider.businessName, priceCad, note.trim(), clock.now())
        change { it.withQuote(jobId, quote) }
        return if (job.customerId == OTHER) take(jobId, quote) { it.customerId == OTHER } else ok()
    }

    override suspend fun withdrawQuote(jobId: String) =
        change { db -> db.copy(quotes = db.quotes + (jobId to db.quotes[jobId].orEmpty().filterNot { it.providerId == db.me })) }

    override fun observeMyQuote(jobId: String): Flow<Outcome<Quote?>> =
        watch { db -> db.quotes[jobId].orEmpty().firstOrNull { it.providerId == db.me } }

    override fun observeQuotes(jobId: String): Flow<Outcome<List<Quote>>> =
        watch { db -> db.quotes[jobId].orEmpty().sortedBy { it.priceCad } }

    override suspend fun acceptQuote(jobId: String, quote: Quote): Outcome<Unit> {
        if (quote !in db.value.quotes[jobId].orEmpty()) return fail(AppError.Conflict)
        return take(jobId, quote) { it.customerId == me }
    }

    private fun Job.isOpenTo(provider: String) = asOf(clock.now()).status == JobStatus.OPEN && customerId != provider &&
        declinedBy != provider && (offeredTo ?: provider) == provider

    private fun Db.withQuote(jobId: String, quote: Quote) =
        copy(quotes = quotes + (jobId to quotes[jobId].orEmpty().filterNot { it.providerId == quote.providerId } + quote))

    private fun take(jobId: String, quote: Quote, by: (Job) -> Boolean): Outcome<Unit> {
        val taken = onJob(jobId, { by(it) && it.isOpenTo(quote.providerId) }) {
            it.copy(status = JobStatus.ACCEPTED, providerId = quote.providerId, offeredTo = null, priceCad = quote.priceCad)
        }
        // Having taken a job, the truck stops being listed.
        if (taken is Outcome.Success) change { db -> db.copy(trips = db.trips.filterNot { it.providerId == quote.providerId }) }
        return taken
    }

    override suspend fun decline(jobId: String) = onJob(jobId, { it.status == JobStatus.OPEN && it.offeredTo == me }) {
        it.copy(status = JobStatus.DECLINED, offeredTo = null, tripId = null, declinedBy = me)
    }

    override suspend fun sendToAnyTruck(jobId: String) =
        onJob(jobId, { it.customerId == me && it.asOf(clock.now()).status.isUnclaimed && it.canGoToAnyTruck }) {
            it.copy(status = JobStatus.OPEN, offeredTo = null, tripId = null)
        }

    override suspend fun advance(jobId: String, to: JobStatus) =
        onJob(jobId, { to != JobStatus.DELIVERED && it.providerId == me && it.status.next == to }) { it.copy(status = to) }

    override suspend fun deliver(jobId: String, photo: DocumentFile): Outcome<Unit> {
        photo.photoProblem?.let { return invalid(it) }
        val path = "proof/$jobId/$me"
        pictures[path] = photo.bytes
        val delivered = onJob(jobId, { it.providerId == me && it.status == JobStatus.ARRIVED }) {
            it.copy(status = JobStatus.DELIVERED, deliveryPhoto = path)
        }
        // That is now where the truck is, so jobs are offered from there.
        if (delivered is Outcome.Success) {
            change { db ->
                val dropoff = db.jobs.first { it.id == jobId }.request.dropoff
                val provider = db.profile.provider?.copy(availableAt = dropoff)
                db.copy(profile = db.profile.copy(provider = provider))
            }
        }
        return delivered
    }

    override suspend fun photo(path: String): Outcome<ByteArray> = pictures[path]?.let { Outcome.Success(it) } ?: fail(AppError.NotAllowed)

    private val trucks = MutableStateFlow(emptyMap<String, LatLng>())

    override fun observeTruck(jobId: String): Flow<LatLng?> = trucks.map { it[jobId] }.distinctUntilChanged()

    override suspend fun shareTruck(jobId: String, at: LatLng): Outcome<Unit> {
        trucks.update { it + (jobId to at) }
        return Outcome.Success(Unit)
    }

    override suspend fun expire(jobId: String) =
        onJob(jobId, { it.customerId == me && it.status.isUnclaimed && it.asOf(clock.now()).status == JobStatus.EXPIRED }) {
            it.copy(status = JobStatus.EXPIRED)
        }

    override suspend fun cancel(jobId: String) =
        onJob(jobId, { it.customerId == me && it.status.customerCanCancel }) { it.copy(status = JobStatus.CANCELLED) }

    override suspend fun rate(jobId: String, stars: Int): Outcome<Unit> {
        if (stars !in 1..5) return invalid(Problem.RATING_OUT_OF_RANGE)
        return onJob(jobId, { it.customerId == me && it.status == JobStatus.DELIVERED && it.rating == null }) {
            it.copy(rating = stars)
        }
    }

    private fun Job.withContact(me: String): Job = when {
        providerId == null -> this
        customerId == me -> copy(contactName = "Hub City Towing (demo)", contactPhone = "506-555-0100")
        else -> copy(contactName = "Demo customer", contactPhone = "506-555-0199".takeIf { status.sharesCustomerPhone })
    }

    private val Db.me: String get() = profile.userId

    private val me: String get() = db.value.profile.userId

    private fun approvedProvider(): ProviderDetails? = db.value.profile.provider?.takeIf { it.status == ProviderStatus.APPROVED }

    override fun observeRating(providerId: String): Flow<Rating> = db.map { it.ratingOf(providerId) }.distinctUntilChanged()

    private fun Db.ratingOf(providerId: String): Rating {
        val stars = jobs.filter { it.providerId == providerId }.mapNotNull { it.rating }
        return Rating(stars.size, stars.sum())
    }

    private fun <T> watch(select: (Db) -> T): Flow<Outcome<T>> = db.map { Outcome.Success(select(it)) }.distinctUntilChanged()

    private fun change(transform: (Db) -> Db): Outcome<Unit> {
        db.update(transform)
        return ok()
    }

    /** Applies [transform] only if [allowed] still holds at the moment of writing. */
    private fun onJob(jobId: String, allowed: (Job) -> Boolean, transform: (Job) -> Job): Outcome<Unit> {
        var applied = false
        db.update { db ->
            applied = false
            db.copy(
                jobs = db.jobs.map { job ->
                    if (job.id == jobId && allowed(job)) transform(job).also { applied = true } else job
                },
            )
        }
        return if (applied) ok() else fail(AppError.Conflict)
    }

    private fun ok(): Outcome<Unit> = Outcome.Success(Unit)
    private fun fail(error: AppError): Outcome<Nothing> = Outcome.Failure(error)
    private fun invalid(problem: Problem) = fail(AppError.Invalid(problem))

    companion object {
        const val CODE_LENGTH = 6
        private const val DEMO_PRICE = 180
        const val ME = "me"
        private const val OTHER = "other"
    }
}
