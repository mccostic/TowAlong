package com.towalong.app.data

import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class DemoBackendTest {
    private val backend = DemoBackend()
    private val request = TowRequest(
        RoadNetwork.town("Salisbury"),
        RoadNetwork.town("Fredericton"),
        Vehicle("Honda", "Civic", "Flat battery", VehicleClass.CAR, 1500, status = VehicleStatus.ROLLS),
    )

    private suspend fun <T> kotlinx.coroutines.flow.Flow<Outcome<T>>.value(): T = assertIs<Outcome.Success<T>>(first()).value

    private suspend fun becomeProvider() {
        backend.applyAsProvider(
            "Me Towing",
            Truck(TruckType.FLATBED, 3000),
            com.towalong.app.model.DocumentKind.entries.associateWith { com.towalong.app.model.DocumentFile("a.pdf", byteArrayOf(1)) },
        )
        backend.setAvailability(RoadNetwork.town("Moncton"), 50)
    }

    @Test
    fun theNumberUsedToSignInIsKept() = runTest {
        backend.sendCode("+15065550123")
        backend.confirmCode("123456")
        assertEquals("+15065550123", (backend.observeProfile().first() as com.towalong.app.model.Outcome.Success).value.phone)
    }

    @Test
    fun onlyProvidersSeeNearbyJobs() = runTest {
        assertTrue(backend.observeNearbyJobs().value().isEmpty())
        becomeProvider()
        assertEquals(listOf("demo-job"), backend.observeNearbyJobs().value().map { it.id })
    }

    @Test
    fun aJobCanOnlyBeAcceptedOnce() = runTest {
        becomeProvider()
        assertIs<Outcome.Success<Unit>>(backend.quote("demo-job", 150, ""))
        assertEquals(Outcome.Failure(AppError.Conflict), backend.quote("demo-job", 150, ""))
    }

    @Test
    fun theCustomerChoosesAQuoteAndThatTruckGetsTheJob() = runTest {
        backend.request(request, null)
        val id = backend.observeMyJobs().value().single().id
        val quote = backend.observeQuotes(id).value().single()
        // One that has changed since it was seen is refused.
        assertEquals(Outcome.Failure(AppError.Conflict), backend.acceptQuote(id, quote.copy(priceCad = quote.priceCad - 1)))
        assertIs<Outcome.Success<Unit>>(backend.acceptQuote(id, quote))
        val job = backend.observeMyJobs().value().single()
        assertEquals(JobStatus.ACCEPTED, job.status)
        assertEquals(quote.providerId to quote.priceCad, job.providerId to job.priceCad)
    }

    @Test
    fun onlyARequestThatRanOutOfTimeCanBeRecordedAsExpired() = runTest {
        backend.request(request.copy(scheduledFor = Instant.fromEpochMilliseconds(1)), null)
        backend.request(request, null)
        val (late, current) = backend.observeMyJobs().value().partition { it.status == JobStatus.EXPIRED }
        assertIs<Outcome.Success<Unit>>(backend.expire(late.single().id))
        assertEquals(Outcome.Failure(AppError.Conflict), backend.expire(current.single().id))
    }

    @Test
    fun jobStatusMovesOneStepAtATime() = runTest {
        becomeProvider()
        backend.quote("demo-job", 150, "")
        assertEquals(Outcome.Failure(AppError.Conflict), backend.advance("demo-job", JobStatus.DELIVERED))
        backend.advance("demo-job", JobStatus.EN_ROUTE)
        backend.advance("demo-job", JobStatus.AT_PICKUP)
        backend.advance("demo-job", JobStatus.LOADED)
        backend.advance("demo-job", JobStatus.IN_TRANSIT)
        backend.advance("demo-job", JobStatus.ARRIVED)
        backend.deliver("demo-job", DocumentFile("proof.jpg", byteArrayOf(1)))
        val job = backend.observeJob("demo-job").value()!!
        assertEquals(JobStatus.DELIVERED, job.status)
        assertEquals(job.request.dropoff, backend.observeProfile().value().provider?.availableAt)
    }

    @Test
    fun bookingATruckOffersItTheJobWithoutSharingAPhone() = runTest {
        val match = assertIs<Outcome.Success<List<com.towalong.app.model.TripMatch>>>(
            backend.observeMatches(request).first(),
        ).value.single()
        backend.request(request, match)
        val job = backend.observeMyJobs().value().single()
        assertEquals(match.trip.providerId, job.offeredTo)
        assertNull(job.contactPhone)
    }
}
