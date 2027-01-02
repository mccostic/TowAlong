package com.towalong.app.firebase

import com.towalong.app.data.Router
import com.towalong.app.data.Telemetry
import com.towalong.app.data.TownPlaces
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseJobsTest {
    private val auth = FakeAuth("customer")
    private val documents = FakeDocuments()
    private var now = Instant.parse("2027-01-10T12:00:00Z")
    private val clock = object : Clock {
        override fun now() = now
    }
    private val files = FakeFiles()
    private val jobs = FirebaseJobRepository(auth, documents, files, Telemetry.None, clock)
    private val trips = FirebaseTripRepository(auth, documents, Telemetry.None, TownPlaces, clock)

    private val request = TowRequest(
        RoadNetwork.town("Salisbury"),
        RoadNetwork.town("Fredericton"),
        Vehicle(
            "Honda",
            "Civic",
            "Flat battery",
            VehicleClass.CAR,
            1324,
            status = VehicleStatus.ROLLS,
            year = 2020,
            size = VehicleSize(463, 188, 142),
        ),
        note = "Blue one",
        scheduledFor = Instant.parse("2027-01-11T09:00:00Z"),
    )

    private suspend fun seed() {
        documents.set("users/customer", mapOf("name" to "Cara", "phone" to "506 555 0123"))
        documents.set("users/truck", mapOf("name" to "Bo", "phone" to "506 555 0124"))
        documents.set(
            "companies/truck",
            mapOf(
                "businessName" to "Bo Towing",
                "truckType" to "FLATBED",
                "maxWeightKg" to 3500L,
                "status" to "APPROVED",
                "availableName" to "Moncton",
                "availableLat" to 46.0878,
                "availableLng" to -64.7782,
                "availableRadiusKm" to 50L,
            ),
        )
    }

    private suspend fun <T> kotlinx.coroutines.flow.Flow<Outcome<T>>.value() = (first() as Outcome.Success).value

    private suspend fun mine(): Job = jobs.observeMyJobs().value().single()

    /** The truck quotes and the customer takes it. A function adds the truck's number, and is stood in for. */
    private suspend fun take(id: String) {
        jobs.quote(id, 150, "")
        auth.userId.value = "customer"
        jobs.acceptQuote(id, jobs.observeQuotes(id).value().single())
        documents.set("jobs/$id/contacts/provider", mapOf("name" to "Bo Towing", "phone" to "506 555 0124"))
        auth.userId.value = "truck"
    }

    /** The job comes first and the other side's number a moment later. */
    private suspend fun contact() = jobs.observeMyJobs()
        .map { (it as Outcome.Success).value.single() }
        .first { it.contactName != null }
        .let { it.contactName to it.contactPhone }

    @Test
    fun aFinishedJobIsReadFromTheHistoryByDate() = runTest {
        seed()
        jobs.request(request, null)
        val id = mine().id
        assertEquals(emptyList(), jobs.observeHistory(now - 1.days, now + 1.days).value())
        jobs.cancel(id)

        assertEquals(emptyList(), jobs.observeMyJobs().value())
        assertEquals(listOf(id), jobs.observeHistory(now - 1.days, now + 1.days).value().map { it.id })
        assertEquals(emptyList(), jobs.observeHistory(now - 30.days, now - 1.days).value())
        assertEquals(JobStatus.CANCELLED, jobs.observeJob(id).value()?.status)
    }

    @Test
    fun aRefusedJobIsNotAskedForAgain() = runTest {
        seed()
        documents.refusesReads = true
        val seen = mutableListOf<Outcome<Job?>>()
        backgroundScope.launch { jobs.observeJob("gone").collect { seen += it } }
        // Long past when it would have been tried again.
        delay(1.minutes)

        assertEquals(listOf<Outcome<Job?>>(Outcome.Failure(AppError.NotAllowed)), seen)
        assertEquals(1, documents.reads)
    }

    @Test
    fun aTruckSeesThePickUpOnlyOnceItHasAccepted() = runTest {
        seed()
        val home = request.pickup.copy(name = "787 Windsor Street", city = "Fredericton")
        val garage = request.dropoff.copy(name = "229 Drummond Street", city = "Moncton")
        jobs.request(request.copy(pickup = home, dropoff = garage), null)

        auth.userId.value = "truck"
        val offered = jobs.observeNearbyJobs().value().single()
        assertEquals("Fredericton" to "Moncton", offered.request.pickup.name to offered.request.dropoff.name)
        assertEquals("Fredericton", jobs.observeJob(offered.id).value()?.request?.pickup?.name)
        take(offered.id)
        assertEquals(home to garage, mine().request.let { it.pickup to it.dropoff })
        assertEquals(150, mine().priceCad)
    }

    @Test
    fun whereATruckLooksIsCalledByItsTown() = runTest {
        seed()
        auth.userId.value = "truck"
        val home = request.pickup.copy(name = "787 Windsor Street", city = "Fredericton")
        FirebaseProfileRepository(auth, documents, files, Telemetry.None).setAvailability(home, 50)
        assertEquals("Fredericton", documents.get("companies/truck")?.get("availableName"))
    }

    @Test
    fun aRequestIsStoredAndReadBackWhole() = runTest {
        seed()
        jobs.request(request, null)
        assertEquals(request, mine().request)
        assertNull(mine().contactPhone)
    }

    @Test
    fun theTruckGetsTheCustomersNumberOnceTheVehicleIsLoaded() = runTest {
        seed()
        jobs.request(request, null)
        auth.userId.value = "truck"
        val id = jobs.observeNearbyJobs().value().single().id
        take(id)
        assertEquals("Cara" to null, contact())
        jobs.advance(id, JobStatus.EN_ROUTE)
        assertEquals("Cara" to null, contact())
        jobs.advance(id, JobStatus.AT_PICKUP)
        jobs.advance(id, JobStatus.LOADED)
        assertEquals("Cara" to "506 555 0123", contact())
        // The customer has the truck's number as soon as it is theirs.
        auth.userId.value = "customer"
        assertEquals("Bo Towing" to "506 555 0124", contact())
    }

    @Test
    fun aRequestsPicturesAreUploadedAndCanBeReadBack() = runTest {
        seed()
        jobs.request(request, null, listOf(listOf(DocumentFile("a.jpg", byteArrayOf(7)))))
        val path = mine().photos.flatten().single()
        assertEquals("image/jpeg", files.uploaded[path])
        assertEquals(7, (jobs.photo(path) as Outcome.Success).value.single())
    }

    @Test
    fun theTruckReportsWhereItIsAndTheCustomerSeesIt() = runTest {
        seed()
        assertNull(jobs.observeTruck("j").first())
        jobs.shareTruck("j", LatLng(46.1, -64.8))
        assertEquals(LatLng(46.1, -64.8), jobs.observeTruck("j").first())
    }

    @Test
    fun deliveringTakesAPicture() = runTest {
        seed()
        jobs.request(request, null)
        auth.userId.value = "truck"
        val id = jobs.observeNearbyJobs().value().single().id
        take(id)
        jobs.advance(id, JobStatus.EN_ROUTE)
        jobs.advance(id, JobStatus.AT_PICKUP)
        jobs.advance(id, JobStatus.LOADED)
        jobs.advance(id, JobStatus.IN_TRANSIT)
        jobs.advance(id, JobStatus.ARRIVED)
        jobs.deliver(id, DocumentFile("proof.jpg", byteArrayOf(1)))
        val delivered = jobs.observeJob(id).value()!!
        assertEquals(JobStatus.DELIVERED, delivered.status)
        assertEquals("proof/$id/truck", delivered.deliveryPhoto)
        // The truck now looks for work from where it left the vehicle, as far around as before.
        val company = documents.get("companies/truck")!!
        assertEquals(request.dropoff.name, company["availableName"])
        assertEquals(request.dropoff.location.lat, company["availableLat"])
        assertEquals(50L, company["availableRadiusKm"])
    }

    @Test
    fun aRefusedChangeMeansSomeoneElseGotThereFirst() = runTest {
        seed()
        documents.refusesWrites = true
        val quote = Quote("truck", "Bo Towing", 150, "", now)
        assertEquals(Outcome.Failure(AppError.Conflict), jobs.acceptQuote("gone", quote))
    }

    @Test
    fun aTruckWithAJobCantBeListed() = runTest {
        seed()
        jobs.request(request, null)
        auth.userId.value = "truck"
        val draft = TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton"))
        trips.post(draft)
        val id = jobs.observeNearbyJobs().value().single().id
        take(id)
        // Booked for tomorrow, and it still counts.
        assertEquals(Outcome.Failure(AppError.Invalid(Problem.BUSY)), trips.post(draft))

        auth.userId.value = "customer"
        jobs.cancel(id)
        auth.userId.value = "truck"
        assertIs<Outcome.Success<Unit>>(trips.post(draft))
    }

    @Test
    fun aListedTruckMatchesACustomerAlongItsRoad() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))
        assertEquals(1, trips.observeMyTrips().value().size)

        auth.userId.value = "customer"
        val found = trips.observeMatches(request.copy(scheduledFor = null)).first() as Outcome.Success<List<TripMatch>>
        assertEquals("Bo Towing", found.value.single().trip.providerName)
    }

    @Test
    fun aStoppedListingLeavesTheCustomersListAtOnce() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))

        auth.userId.value = "customer"
        val seen = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            trips.observeMatches(request.copy(scheduledFor = null)).collect { seen += (it as Outcome.Success).value.size }
        }
        documents.delete("trips/truck")
        assertEquals(listOf(1, 0), seen)
    }

    @Test
    fun theAddedTimeIsWhatTheRoadsSay() = runTest {
        seed()
        auth.userId.value = "truck"
        // Ten minutes for every leg driven: two more legs with the tow than without it.
        val roads = object : Router by TownPlaces {
            override suspend fun drivingTime(stops: List<LatLng>) = Outcome.Success((10 * (stops.size - 1)).minutes)
        }
        val listings = FirebaseTripRepository(auth, documents, Telemetry.None, roads, clock)
        listings.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))

        auth.userId.value = "customer"
        val found = listings.observeMatches(request.copy(scheduledFor = null)).first() as Outcome.Success<List<TripMatch>>
        assertEquals(20, found.value.single().addedMinutes)
    }

    @Test
    fun aListingComesDownAfterAnHour() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))
        val mine = mutableListOf<Int>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            trips.observeMyTrips().collect { mine += (it as Outcome.Success).value.size }
        }
        now += Trip.LISTING_TIME
        testScheduler.advanceTimeBy(Trip.LISTING_TIME)
        testScheduler.runCurrent()
        assertEquals(listOf(1, 0), mine)

        auth.userId.value = "customer"
        val found = trips.observeMatches(request.copy(scheduledFor = null)).first() as Outcome.Success<List<TripMatch>>
        assertEquals(0, found.value.size)
    }

    @Test
    fun listingARouteTakesJobsNearWhereItStarts() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))

        val company = documents.get("companies/truck")!!
        assertEquals("Moncton", company["availableName"])
        assertEquals(RoadNetwork.town("Moncton").location.lat, company["availableLat"])
    }

    @Test
    fun aListedTruckIsShownWithItsStars() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))
        documents.set("ratings/truck", mapOf("count" to 2L, "total" to 9L))

        auth.userId.value = "customer"
        val found = trips.observeMatches(request.copy(scheduledFor = null)).first() as Outcome.Success<List<TripMatch>>
        assertEquals(Rating(count = 2, total = 9), found.value.single().trip.rating)
    }

    @Test
    fun aBookingReachesTheTruckThatWasBooked() = runTest {
        seed()
        auth.userId.value = "truck"
        trips.post(TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton")))

        auth.userId.value = "customer"
        val asked = request.copy(scheduledFor = null)
        val match = (trips.observeMatches(asked).first() as Outcome.Success<List<TripMatch>>).value.single()
        jobs.request(asked, match)

        auth.userId.value = "truck"
        assertEquals("truck", jobs.observeMyJobs().value().single().offeredTo)

        // Turned down, it waits for the customer, who offers it to everyone.
        val id = jobs.observeMyJobs().value().single().id
        jobs.decline(id)
        auth.userId.value = "customer"
        assertEquals(JobStatus.DECLINED, jobs.observeMyJobs().value().single().status)
        jobs.sendToAnyTruck(id)
        val released = jobs.observeMyJobs().value().single()
        assertEquals(JobStatus.OPEN to null, released.status to released.offeredTo)

        // Everyone nearby may have it now, but not the truck that said no.
        auth.userId.value = "truck"
        assertEquals(emptyList(), jobs.observeNearbyJobs().value())
        assertEquals(emptyList(), jobs.observeMyJobs().value())
    }

    @Test
    fun onlyAnApprovedCompanyCanListATruck() = runTest {
        seed()
        val draft = TripDraft(RoadNetwork.town("Moncton"), RoadNetwork.town("Fredericton"))
        assertEquals(Outcome.Failure(AppError.NotAllowed), trips.post(draft))
    }
}
