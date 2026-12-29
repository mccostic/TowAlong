package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import com.towalong.app.data.TownPlaces
import com.towalong.app.model.AppError
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest

class FirebaseJobsTest {
    private val auth = FakeAuth("customer")
    private val documents = FakeDocuments()
    private val clock = object : Clock {
        override fun now() = Instant.parse("2027-01-10T12:00:00Z")
    }
    private val jobs = FirebaseJobRepository(auth, documents, Telemetry.None, clock)
    private val trips = FirebaseTripRepository(auth, documents, Telemetry.None, TownPlaces, clock)

    private val request = TowRequest(
        RoadNetwork.town("Salisbury"), RoadNetwork.town("Fredericton"),
        Vehicle("Honda", "Civic", "Flat battery", VehicleClass.CAR, 1500, rolls = true),
        note = "Blue one", scheduledFor = Instant.parse("2027-01-11T09:00:00Z"),
    )

    private suspend fun seed() {
        documents.set("users/customer", mapOf("name" to "Cara", "phone" to "506 555 0123"))
        documents.set("users/truck", mapOf("name" to "Bo", "phone" to "506 555 0124"))
        documents.set(
            "companies/truck",
            mapOf(
                "businessName" to "Bo Towing", "truckType" to "FLATBED", "maxWeightKg" to 3500L,
                "status" to "APPROVED", "availableName" to "Moncton", "availableLat" to 46.0878,
                "availableLng" to -64.7782, "availableRadiusKm" to 50L,
            ),
        )
    }

    private suspend fun <T> kotlinx.coroutines.flow.Flow<Outcome<T>>.value() = (first() as Outcome.Success).value

    private suspend fun mine(): Job = jobs.observeMyJobs().value().single()

    /** The job comes first and the other side's number a moment later. */
    private suspend fun contact() = jobs.observeMyJobs()
        .map { (it as Outcome.Success).value.single() }
        .first { it.contactName != null }
        .let { it.contactName to it.contactPhone }

    @Test
    fun aRequestIsStoredAndReadBackWhole() = runTest {
        seed()
        jobs.request(request, null)
        assertEquals(request, mine().request)
        assertNull(mine().contactPhone)
    }

    @Test
    fun anAcceptedJobShowsEachSideTheOthersNumber() = runTest {
        seed()
        jobs.request(request, null)
        auth.userId.value = "truck"
        val open = jobs.observeNearbyJobs().value().single()
        jobs.accept(open.id)
        assertEquals("Cara" to "506 555 0123", contact())
        auth.userId.value = "customer"
        assertEquals("Bo Towing" to "506 555 0124", contact())
        assertEquals(JobStatus.ACCEPTED, mine().status)
    }

    @Test
    fun aRefusedChangeMeansSomeoneElseGotThereFirst() = runTest {
        seed()
        documents.refusesWrites = true
        auth.userId.value = "truck"
        assertEquals(Outcome.Failure(AppError.Conflict), jobs.accept("gone"))
    }

    @Test
    fun aListedTruckMatchesACustomerAlongItsRoad() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton"), 180))
        assertEquals(1, trips.observeMyTrips().value().size)

        auth.userId.value = "customer"
        val found = trips.findMatches(request.copy(scheduledFor = null)) as Outcome.Success<List<TripMatch>>
        assertEquals("Bo Towing" to 180, found.value.single().trip.let { it.providerName to it.priceCad })
    }

    @Test
    fun onlyAnApprovedCompanyCanListATruck() = runTest {
        seed()
        val draft = TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton"), null)
        assertEquals(Outcome.Failure(AppError.NotAllowed), trips.post(draft))
    }
}
