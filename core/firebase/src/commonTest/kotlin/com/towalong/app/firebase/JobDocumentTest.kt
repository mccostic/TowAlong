package com.towalong.app.firebase

import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant

class JobDocumentTest {

    private val civic = Vehicle(
        "Honda",
        "Civic",
        "Flat battery",
        VehicleClass.CAR,
        1324,
        VehicleStatus.ROLLS,
        2020,
        VehicleSize(463, 188, 142),
    )
    private val bike = Vehicle("Yamaha", "R3", "", VehicleClass.MOTORCYCLE, 170, VehicleStatus.IMMOBILE)

    private fun job(more: List<Vehicle>) = Job(
        "j",
        "a",
        TowRequest(Place("A", LatLng(46.0, -64.0)), Place("B", LatLng(45.0, -66.0)), civic, moreVehicles = more),
        JobStatus.OPEN,
        Instant.fromEpochMilliseconds(1),
    )

    @Test
    fun everyVehicleComesBackAsItWasStored() {
        val stored = job(listOf(bike))
        assertEquals(stored.request.vehicles, jobOf("j", jobFields(stored)).request.vehicles)
    }

    @Test
    fun picturesStayWithTheirVehicle() {
        val photos = listOf(emptyList(), listOf("jobs/a/j/1-0"))
        assertEquals(photos, jobOf("j", jobFields(job(listOf(bike)).copy(photos = photos))).photos)
    }

    @Test
    fun aRequestAskedAgainRemembersTheOneBefore() {
        val again = job(emptyList()).let { it.copy(request = it.request.copy(repeatOf = "old")) }
        assertEquals("old", jobOf("j", jobFields(again)).request.repeatOf)
        assertFalse("repeatOf" in jobFields(job(emptyList())))
    }

    /** So that a single vehicle is accepted by rules that don't know about several. */
    @Test
    fun oneVehicleIsStoredAsBefore() {
        assertFalse("moreVehicles" in jobFields(job(emptyList())))
    }
}
