package com.towalong.app.supabase

import com.towalong.app.model.AppError
import com.towalong.app.model.JobStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.serialization.json.Json

class RowsTest {
    /** Copied from what request_job returns in supabase/tests. */
    @Test
    fun decodesAJobAsTheDatabaseWritesIt() {
        val json = """{"id":"j1","note":"","rolls":true,"rating":null,"status":"OPEN","trip_id":"t1",
            "weight_kg":1500,"created_at":"2026-12-29T03:09:08.299948+00:00","offered_to":"p1",
            "pickup_lat":46.036,"pickup_lng":-65.047,"customer_id":"c1","dropoff_lat":45.8487,
            "dropoff_lng":-66.479,"pickup_name":"Salisbury","provider_id":null,"contact_name":null,
            "dropoff_name":"Oromocto","contact_phone":null,"scheduled_for":null,"vehicle_class":"CAR",
            "vehicle_description":"Sedan"}"""

        val job = Json.decodeFromString<JobRow>(json).toModel()

        assertEquals(JobStatus.OPEN, job.status)
        assertEquals("Salisbury", job.request.pickup.name)
        assertNull(job.contactPhone)
    }

    @Test
    fun mapsTheStatusCodesTheDatabaseRaises() {
        assertEquals(AppError.Conflict, errorForStatus(409, null))
        assertEquals(AppError.NotAllowed, errorForStatus(403, null))
        assertEquals(AppError.Invalid("Enter a business name"), errorForStatus(400, "Enter a business name"))
    }
}
