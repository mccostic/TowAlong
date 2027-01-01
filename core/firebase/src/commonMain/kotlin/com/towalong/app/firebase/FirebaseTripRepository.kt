package com.towalong.app.firebase

import com.towalong.app.data.Router
import com.towalong.app.data.Telemetry
import com.towalong.app.data.TripRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.RouteMatcher
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.townOrName
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.transformLatest

/** `trips/{providerId}`: one listing per truck. Customers match against them on their own phone. */
internal class FirebaseTripRepository(
    private val auth: AuthSdk,
    private val documents: DocumentSdk,
    private val telemetry: Telemetry,
    private val router: Router,
    private val clock: Clock,
) : TripRepository {

    private fun userId(): String = auth.currentUserId ?: throw FirebaseFailure(AppError.NotAllowed)
    private fun path(uid: String) = "trips/$uid"

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMyTrips(): Flow<Outcome<List<Trip>>> = signedIn { uid ->
        documents.observe(path(uid)).transformLatest { data ->
            val trip = data?.let { tripOf(uid, it) }?.takeIf { it.isLive() }
            emit(listOfNotNull(trip))
            // Gone on time, without waiting for the server to delete it.
            if (trip != null) {
                delay(trip.expiresAt - clock.now())
                emit(emptyList())
            }
        }
    }

    private fun Trip.isLive() = expiresAt > clock.now()

    private fun others(me: String, found: Map<String, Map<String, Any?>>) =
        found.filterKeys { it != me }.mapNotNull { (id, data) -> tripOf(id, data) }

    override suspend fun post(draft: TripDraft): Outcome<Unit> {
        if (draft.origin == draft.destination) return Outcome.Failure(AppError.Invalid(Problem.SAME_PLACES))
        // A straight line would match the wrong people, so no road means no listing.
        val route = when (val found = router.route(draft.origin, draft.destination)) {
            is Outcome.Success -> found.value
            is Outcome.Failure -> return found
        }
        return telemetry.attempt {
            val uid = userId()
            val provider = profileOf(uid, null, documents.get("companies/$uid")).provider
            if (provider?.status != ProviderStatus.APPROVED) throw FirebaseFailure(AppError.NotAllowed)
            val taken = documents.observeWhere("jobs", mapOf("providerId" to uid), among = "status" to CURRENT_STATES).first()
            if (taken.any { (id, data) -> jobOf(id, data).keepsBusy(uid) }) throw FirebaseFailure(AppError.Invalid(Problem.BUSY))
            val trip = Trip(
                id = uid, providerId = uid, providerName = provider.businessName,
                origin = draft.origin, destination = draft.destination, route = route,
                departure = clock.now(), truck = provider.truck,
                maxDetourKm = RouteMatcher.MAX_DETOUR_KM, priceCad = draft.priceCad,
            )
            // Setting off from somewhere says where the truck is, so jobs are offered around there.
            val here = mapOf(
                "availableName" to draft.origin.townOrName,
                "availableLat" to draft.origin.location.lat,
                "availableLng" to draft.origin.location.lng,
            )
            documents.write(listOf(Write.Set(path(uid), tripFields(trip)), Write.Update("companies/$uid", here)))
            telemetry.event("trip_posted")
        }
    }

    override suspend fun withdraw(tripId: String): Outcome<Unit> = telemetry.attempt { documents.delete(path(tripId)) }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeMatches(request: TowRequest): Flow<Outcome<List<TripMatch>>> = signedIn { uid ->
        // Kept while this customer looks, so a change to one listing doesn't ask for every road again.
        val times = mutableMapOf<List<LatLng>, Duration>()
        // Trucks can be booked without their stars, so failing to read those must not empty the list.
        val ratings = documents.observeWhere(RATINGS).catch { emit(emptyMap()) }
        combine(documents.observeWhere("trips"), ratings) { trips, rated ->
            RouteMatcher.rank(others(uid, trips).filter { it.isLive() }.map { it.copy(rating = ratingOf(rated[it.providerId])) }, request)
        }
            .distinctUntilChanged()
            .mapLatest { matches -> byRoad(matches, request, times) }
    }

    /** Replaces each rough estimate of the added time with what the roads say, where they can be asked. */
    private suspend fun byRoad(matches: List<TripMatch>, request: TowRequest, times: MutableMap<List<LatLng>, Duration>) = coroutineScope {
        suspend fun time(stops: List<LatLng>): Duration? =
            times[stops] ?: (router.drivingTime(stops) as? Outcome.Success)?.value?.also { times[stops] = it }

        matches.map { match ->
            async {
                val from = match.trip.origin.location
                val to = match.trip.destination.location
                val direct = time(listOf(from, to))
                val towing = time(listOf(from, request.pickup.location, request.dropoff.location, to))
                if (direct == null || towing == null) {
                    match
                } else {
                    match.copy(addedMinutes = (towing - direct).toDouble(DurationUnit.MINUTES).roundToInt().coerceAtLeast(0))
                }
            }
        }.awaitAll().sortedWith(compareBy<TripMatch> { it.addedMinutes }.thenBy { it.trip.departure })
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> signedIn(watch: (String) -> Flow<T>): Flow<Outcome<T>> = auth.userId
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else watch(uid).outcomes(telemetry) }
}
