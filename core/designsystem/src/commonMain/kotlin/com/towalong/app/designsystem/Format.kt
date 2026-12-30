package com.towalong.app.designsystem

import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.TruckType
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

fun Instant.label(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val time = toLocalDateTime(zone)
    val month = time.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    return "$month ${time.day}, ${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

val TruckType.label: String get() = if (this == TruckType.FLATBED) "Flatbed" else "Wheel-lift"

val DocumentKind.label: String
    get() = when (this) {
        DocumentKind.DRIVER_LICENCE -> "Driver's licence"
        DocumentKind.VEHICLE_REGISTRATION -> "Vehicle registration"
        DocumentKind.INSURANCE -> "Insurance"
    }

val VehicleStatus.label: String
    get() = when (this) {
        VehicleStatus.RUNS -> "Starts and drives"
        VehicleStatus.ROLLS -> "Doesn't start, but rolls"
        VehicleStatus.IMMOBILE -> "Can't roll: has to be lifted on"
    }

val VehicleSize.label: String get() = "$lengthCm × $widthCm × $heightCm cm (length × width × height)"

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

val Availability.label: String
    get() = when (this) {
        Availability.AVAILABLE -> "Available"
        Availability.ON_JOB -> "On a job"
        Availability.NOT_AVAILABLE -> "Not available"
    }
