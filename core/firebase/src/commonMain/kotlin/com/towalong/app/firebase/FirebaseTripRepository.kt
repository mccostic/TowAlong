package com.towalong.app.firebase

import com.towalong.app.model.Problem
import com.towalong.app.data.Router
import com.towalong.app.data.Telemetry
import com.towalong.app.data.TripRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.RouteMatcher
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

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
    private fun Trip.isUnderWay() = RouteMatcher.progress(this, clock.now()) < 1.0

    override fun observeMyTrips(): Flow<Outcome<List<Trip>>> = signedIn { uid ->
        documents.observe(path(uid)).map { data ->
            listOfNotNull(data?.let { tripOf(uid, it) }).filter { it.isUnderWay() }
        }
    }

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
            val taken = documents.observeWhere("jobs", mapOf("providerId" to uid)).first()
            if (taken.any { (id, data) -> jobOf(id, data).keepsBusy(uid) }) throw FirebaseFailure(AppError.Invalid(Problem.BUSY))
            val trip = Trip(
                id = uid, providerId = uid, providerName = provider.businessName,
                origin = draft.origin, destination = draft.destination, route = route,
                departure = clock.now(), truck = provider.truck,
                maxDetourKm = RouteMatcher.MAX_DETOUR_KM, priceCad = draft.priceCad,
            )
            documents.set(path(uid), tripFields(trip))
            telemetry.event("trip_posted")
        }
    }

    override suspend fun withdraw(tripId: String): Outcome<Unit> = telemetry.attempt { documents.delete(path(tripId)) }

    override suspend fun findMatches(request: TowRequest): Outcome<List<TripMatch>> = telemetry.attempt {
        RouteMatcher.rank(others(userId(), documents.observeWhere("trips").first()), request, clock.now())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> signedIn(watch: (String) -> Flow<T>): Flow<Outcome<T>> = auth.userId
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else watch(uid).outcomes(telemetry) }
}
