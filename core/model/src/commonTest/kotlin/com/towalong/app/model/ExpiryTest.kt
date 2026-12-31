package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class ExpiryTest {
    private val asked = Instant.parse("2027-01-10T09:00:00Z")
    private val place = Place("Moncton", LatLng(46.0878, -64.7782))

    private fun job(scheduledFor: Instant? = null, status: JobStatus = JobStatus.OPEN) = Job(
        id = "j",
        customerId = "a",
        status = status,
        createdAt = asked,
        request = TowRequest(
            place,
            place.copy(name = "Dieppe"),
            Vehicle("Mazda", "3", "", VehicleClass.CAR, 1300, VehicleStatus.RUNS),
            scheduledFor = scheduledFor,
        ),
    )

    @Test
    fun aRequestForNowLastsADay() {
        assertEquals(JobStatus.OPEN, job().asOf(asked + 24.hours - 1.minutes).status)
        assertEquals(JobStatus.EXPIRED, job().asOf(asked + 24.hours).status)
    }

    @Test
    fun aBookedTimeHasAnHoursGraceHoweverLongAgoItWasAsked() {
        val later = asked + 72.hours
        assertEquals(JobStatus.OPEN, job(later).asOf(later + 59.minutes).status)
        assertEquals(JobStatus.EXPIRED, job(later).asOf(later + 1.hours).status)
    }

    @Test
    fun aJobSomeoneTookNeverExpires() {
        assertEquals(JobStatus.ACCEPTED, job(status = JobStatus.ACCEPTED).asOf(asked + 1000.hours).status)
    }
}
