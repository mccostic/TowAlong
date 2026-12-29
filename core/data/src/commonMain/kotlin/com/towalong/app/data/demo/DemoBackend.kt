package com.towalong.app.data.demo

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Session
import com.towalong.app.data.TripRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.RouteMatcher
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.distanceKmTo
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The whole product in memory, used until a Supabase project is configured and in tests. It seeds one
 * other provider and one waiting customer so both sides can be tried alone. Providers who apply here
 * are approved on the spot; the real backend waits for a person.
 */
class DemoBackend(
    private val clock: Clock = Clock.System,
    seed: Boolean = true,
) : AuthRepository, ProfileRepository, TripRepository, JobRepository {

    private data class Db(
        val userId: String? = null,
        val profile: Profile = Profile(ME, "", ""),
        val trips: List<Trip> = emptyList(),
        val jobs: List<Job> = emptyList(),
        val nextId: Int = 1,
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
                    id = "demo-job", customerId = OTHER,
                    request = TowRequest(
                        moncton, RoadNetwork.town("Salisbury"),
                        Vehicle("Blue hatchback, flat battery", VehicleClass.CAR, 1300, rolls = true),
                    ),
                    status = JobStatus.OPEN, createdAt = clock.now(),
                ),
            ),
        )
    }

    override val session: Flow<Session> =
        db.map { if (it.userId == null) Session.SignedOut else Session.SignedIn(it.userId) }.distinctUntilChanged()

    override suspend fun sendCode(email: String): Outcome<Unit> =
        if ('@' in email) ok() else invalid("Enter an email address")

    override suspend fun verifyCode(email: String, code: String): Outcome<Unit> {
        if (code.length != CODE_LENGTH) return invalid("Enter the $CODE_LENGTH-digit code")
        db.update { it.copy(userId = ME) }
        return ok()
    }

    override suspend fun signOut(): Outcome<Unit> {
        db.update { it.copy(userId = null) }
        return ok()
    }

    override fun observeProfile(): Flow<Outcome<Profile>> = watch { it.profile }

    override suspend fun saveContact(name: String, phone: String) = change { db ->
        db.copy(profile = db.profile.copy(name = name.trim(), phone = phone.trim()))
    }

    override suspend fun applyAsProvider(businessName: String, truck: Truck) = change { db ->
        db.copy(
            profile = db.profile.copy(
                provider = ProviderDetails(businessName.trim(), truck, ProviderStatus.APPROVED),
            ),
        )
    }

    override suspend fun uploadDocument(kind: DocumentKind, fileName: String, bytes: ByteArray): Outcome<Unit> {
        val provider = db.value.profile.provider ?: return fail(AppError.NotAllowed)
        return change { it.copy(profile = it.profile.copy(provider = provider.copy(documents = provider.documents + kind))) }
    }

    override suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit> {
        val provider = approvedProvider() ?: return fail(AppError.NotAllowed)
        return change {
            it.copy(profile = it.profile.copy(provider = provider.copy(availableAt = at, availableRadiusKm = radiusKm)))
        }
    }

    override fun observeMyTrips(): Flow<Outcome<List<Trip>>> =
        watch { db -> db.trips.filter { it.providerId == ME && it.isUnderWay() } }

    override fun observeHeadingOut(): Flow<Outcome<List<Trip>>> =
        watch { db -> db.trips.filter { it.providerId != ME && it.isUnderWay() } }

    private fun Trip.isUnderWay() = RouteMatcher.progress(this, clock.now()) < 1.0

    override suspend fun post(draft: TripDraft): Outcome<Unit> {
        val provider = approvedProvider() ?: return fail(AppError.NotAllowed)
        if (draft.origin == draft.destination) return invalid("Pick two different towns")
        return change { db ->
            db.copy(
                trips = db.trips.filterNot { it.providerId == ME } + Trip(
                    id = "trip-${db.nextId}", providerId = ME, providerName = provider.businessName,
                    origin = draft.origin, destination = draft.destination,
                    route = RoadNetwork.route(draft.origin, draft.destination), departure = clock.now(),
                    truck = provider.truck, maxDetourKm = RouteMatcher.MAX_DETOUR_KM, priceCad = draft.priceCad,
                ),
                nextId = db.nextId + 1,
            )
        }
    }

    override suspend fun withdraw(tripId: String): Outcome<Unit> = change { db ->
        db.copy(trips = db.trips.filterNot { it.id == tripId && it.providerId == ME })
    }

    override suspend fun findMatches(request: TowRequest): Outcome<List<TripMatch>> =
        Outcome.Success(RouteMatcher.rank(db.value.trips.filter { it.providerId != ME }, request, clock.now()))

    override fun observeMyJobs(): Flow<Outcome<List<Job>>> = watch { db ->
        db.jobs.filter { it.customerId == ME || it.providerId == ME || it.offeredTo == ME }
            .sortedByDescending { it.createdAt }
            .map { it.withContact() }
    }

    override fun observeNearbyJobs(): Flow<Outcome<List<Job>>> = watch { db ->
        val provider = db.profile.provider
        val at = provider?.availableAt
        if (provider == null || at == null) emptyList() else db.jobs.filter { job ->
            job.status == JobStatus.OPEN && job.offeredTo == null && job.customerId != ME &&
                provider.truck.canCarry(job.request.vehicle) &&
                job.request.pickup.location.distanceKmTo(at.location) <= provider.availableRadiusKm
        }
    }

    override suspend fun request(request: TowRequest, match: TripMatch?): Outcome<Job> {
        if (request.pickup == request.dropoff) return invalid("Pick-up and drop-off are the same")
        var created: Job? = null
        db.update { db ->
            val job = Job(
                id = "job-${db.nextId}", customerId = ME, request = request, status = JobStatus.OPEN,
                createdAt = clock.now(), offeredTo = match?.trip?.providerId, tripId = match?.trip?.id,
            )
            created = job
            db.copy(jobs = db.jobs + job, nextId = db.nextId + 1)
        }
        return Outcome.Success(created!!)
    }

    override suspend fun accept(jobId: String): Outcome<Unit> {
        if (approvedProvider() == null) return fail(AppError.NotAllowed)
        return onJob(jobId, { it.status == JobStatus.OPEN && it.customerId != ME && (it.offeredTo ?: ME) == ME }) {
            it.copy(status = JobStatus.ACCEPTED, providerId = ME, offeredTo = null)
        }
    }

    override suspend fun decline(jobId: String) =
        onJob(jobId, { it.status == JobStatus.OPEN && it.offeredTo == ME }) { it.copy(offeredTo = null, tripId = null) }

    override suspend fun advance(jobId: String, to: JobStatus) =
        onJob(jobId, { it.providerId == ME && it.status.next == to }) { it.copy(status = to) }

    override suspend fun cancel(jobId: String) =
        onJob(jobId, { it.customerId == ME && it.status.customerCanCancel }) { it.copy(status = JobStatus.CANCELLED) }

    override suspend fun rate(jobId: String, stars: Int): Outcome<Unit> {
        if (stars !in 1..5) return invalid("Rate from 1 to 5")
        return onJob(jobId, { it.customerId == ME && it.status == JobStatus.DELIVERED && it.rating == null }) {
            it.copy(rating = stars)
        }
    }

    private fun Job.withContact(): Job = when {
        providerId == null -> this
        customerId == ME -> copy(contactName = "Hub City Towing (demo)", contactPhone = "506-555-0100")
        else -> copy(contactName = "Demo customer", contactPhone = "506-555-0199")
    }

    private fun approvedProvider(): ProviderDetails? =
        db.value.profile.provider?.takeIf { it.status == ProviderStatus.APPROVED }

    private fun <T> watch(select: (Db) -> T): Flow<Outcome<T>> =
        db.map { Outcome.Success(select(it)) }.distinctUntilChanged()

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
    private fun invalid(reason: String) = fail(AppError.Invalid(reason))

    companion object {
        const val CODE_LENGTH = 6
        const val ME = "me"
        private const val OTHER = "other"
    }
}
