package com.towalong.app.designsystem

import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.TruckType
import com.towalong.app.model.VehicleClass
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

fun Instant.label(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val time = toLocalDateTime(zone)
    val month = time.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "$month ${time.day}, ${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

/** [hour] o'clock, [daysAhead] days after [now], on the phone's own calendar. */
fun timeOn(now: Instant, daysAhead: Int, hour: Int, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): Instant {
    val date = now.toLocalDateTime(zone).date.plus(DatePeriod(days = daysAhead))
    // An hour skipped or repeated by a clock change is read with the offset from before it.
    return LocalDateTime(date, LocalTime(hour, 0)).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE)
}

val TruckType.label: String get() = if (this == TruckType.FLATBED) "Flatbed" else "Wheel-lift"

val VehicleClass.label: String
    get() = when (this) {
        VehicleClass.MOTORCYCLE -> "Motorcycle"
        VehicleClass.CAR -> "Car"
        VehicleClass.SUV -> "SUV"
        VehicleClass.PICKUP -> "Pickup"
        VehicleClass.VAN -> "Van"
    }

/** Typical weights, so a customer doesn't have to know theirs. */
val VehicleClass.typicalWeightKg: Int
    get() = when (this) {
        VehicleClass.MOTORCYCLE -> 300
        VehicleClass.CAR -> 1500
        VehicleClass.SUV -> 2100
        VehicleClass.PICKUP -> 2700
        VehicleClass.VAN -> 2600
    }

val JobStatus.label: String
    get() = when (this) {
        JobStatus.OPEN -> "Looking for a truck"
        JobStatus.ACCEPTED -> "Truck confirmed"
        JobStatus.EN_ROUTE -> "Truck on the way"
        JobStatus.LOADED -> "Vehicle loaded"
        JobStatus.DELIVERED -> "Delivered"
        JobStatus.CANCELLED -> "Cancelled"
    }

val Job.routeLabel: String get() = "${request.pickup.name} → ${request.dropoff.name}"
