package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class StopsTest {
    private fun place(name: String, lng: Double) = Place(name, LatLng(46.0, lng))

    private fun job(id: String, status: JobStatus, from: Double, to: Double) = Job(
        id,
        "c",
        TowRequest(
            place("from $id", from),
            place("to $id", to),
            Vehicle("Honda", "Civic", "", VehicleClass.CAR, 1300, VehicleStatus.ROLLS),
        ),
        status,
        Instant.fromEpochMilliseconds(0),
        providerId = "b",
    )

    private fun order(vararg jobs: Job) = stops("b", jobs.toList(), LatLng(46.0, -64.0)).map { it.place.name }

    @Test
    fun aDropOffOnTheWayComesBeforeOneFartherOn() {
        val far = job("far", JobStatus.IN_TRANSIT, -64.0, -67.0)
        val near = job("near", JobStatus.LOADED, -64.0, -65.0)
        assertEquals(listOf("to near", "to far"), order(far, near))
    }

    @Test
    fun aPickUpOnTheWayIsTakenAndItsDropOffPlacedAfterIt() {
        val aboard = job("a", JobStatus.LOADED, -64.0, -67.0)
        val waiting = job("w", JobStatus.ACCEPTED, -64.5, -65.5)
        assertEquals(listOf("from w", "to w", "to a"), order(aboard, waiting))
    }

    @Test
    fun theNearestPickUpIsFirstWhicheverJobIsListedFirst() {
        val far = job("far", JobStatus.ACCEPTED, -66.0, -67.0)
        val near = job("near", JobStatus.ACCEPTED, -64.1, -64.2)
        assertEquals(listOf("from near", "to near", "from far", "to far"), order(far, near))
    }

    @Test
    fun aDropOffCloserThanTheNextPickUpIsMadeFirst() {
        val aboard = job("a", JobStatus.LOADED, -63.0, -64.2)
        val waiting = job("w", JobStatus.ACCEPTED, -64.5, -65.0)
        assertEquals(listOf("to a", "from w", "to w"), order(waiting, aboard))
    }

    @Test
    fun finishedJobsAreNoStop() {
        assertEquals(emptyList(), order(job("d", JobStatus.DELIVERED, -64.0, -65.0)))
    }
}
