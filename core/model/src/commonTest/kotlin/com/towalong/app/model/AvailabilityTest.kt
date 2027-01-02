package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class AvailabilityTest {

    private val now = Instant.parse("2027-01-10T12:00:00Z")
    private val company = ProviderDetails("Bo Towing", Truck(TruckType.FLATBED, 3500), ProviderStatus.APPROVED)

    private fun job(status: JobStatus, scheduledFor: Instant? = null) = Job(
        "j",
        "a",
        TowRequest(
            Place("A", LatLng(46.0, -64.0)),
            Place("B", LatLng(45.0, -66.0)),
            Vehicle("Honda", "Civic", "", VehicleClass.CAR, 1324, VehicleStatus.ROLLS),
            scheduledFor = scheduledFor,
        ),
        status,
        now,
        providerId = "b",
    )

    private fun of(job: Job) = company.availability("b", listOf(job))

    @Test
    fun aJobInHandMakesTheTruckBusyUntilItIsOver() {
        assertEquals(Availability.ON_JOB, of(job(JobStatus.ACCEPTED)))
        assertEquals(Availability.ON_JOB, of(job(JobStatus.ARRIVED)))
        assertEquals(Availability.AVAILABLE, of(job(JobStatus.DELIVERED)))
        assertEquals(Availability.AVAILABLE, of(job(JobStatus.CANCELLED)))
    }

    @Test
    fun aJobBookedForLaterCountsToo() {
        assertEquals(Availability.ON_JOB, of(job(JobStatus.ACCEPTED, now + 3.days)))
    }

    @Test
    fun switchingOffOutranksEverything() {
        assertEquals(Availability.NOT_AVAILABLE, company.copy(takingWork = false).availability("b", emptyList()))
    }

    @Test
    fun aLoadedFlatbedTakesWhatStillFitsAlongItsWay() {
        val aboard = job(JobStatus.LOADED)
        val next = job(JobStatus.OPEN).copy(id = "k", providerId = null)
        assertEquals(Availability.AVAILABLE, of(aboard))
        assertTrue(company.isOffered(next, "b", listOf(aboard)))
        // Too heavy with what is already there.
        val heavy = next.copy(request = next.request.copy(vehicle = next.request.vehicle.copy(weightKg = 2500)))
        assertFalse(company.isOffered(heavy, "b", listOf(aboard)))
        // Picked up far from the way it is going.
        val away = next.copy(request = next.request.copy(pickup = Place("C", LatLng(48.0, -60.0))))
        assertFalse(company.isOffered(away, "b", listOf(aboard)))
        // A wheel lift carries one.
        val wheelLift = company.copy(truck = Truck(TruckType.WHEEL_LIFT, 3500))
        assertEquals(Availability.ON_JOB, wheelLift.availability("b", listOf(aboard)))
    }
}
