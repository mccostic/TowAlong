package com.towalong.app.designsystem

import androidx.compose.runtime.Composable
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
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** Such as "Jan 12, 14:05", in the order the language puts it. */
@Composable
fun Instant.label(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val time = toLocalDateTime(zone)
    val month = stringArrayResource(Res.array.months_short)[time.month.ordinal]
    val clock = clockLabel(zone)
    return stringResource(Res.string.date_time, month, time.day, clock)
}

/** The time of day alone, such as "14:05". */
fun Instant.clockLabel(zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String {
    val time = toLocalDateTime(zone)
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

val TruckType.label: String
    @Composable get() = stringResource(
        when (this) {
            TruckType.FLATBED -> Res.string.truck_flatbed
            TruckType.WHEEL_LIFT -> Res.string.truck_wheel_lift
        },
    )

val DocumentKind.label: String
    @Composable get() = stringResource(
        when (this) {
            DocumentKind.DRIVER_LICENCE -> Res.string.doc_licence
            DocumentKind.VEHICLE_REGISTRATION -> Res.string.doc_registration
            DocumentKind.INSURANCE -> Res.string.doc_insurance
        },
    )

val VehicleStatus.label: String
    @Composable get() = stringResource(
        when (this) {
            VehicleStatus.RUNS -> Res.string.status_runs
            VehicleStatus.ROLLS -> Res.string.status_rolls
            VehicleStatus.IMMOBILE -> Res.string.status_immobile
        },
    )

val VehicleSize.label: String
    @Composable get() = stringResource(Res.string.vehicle_size, lengthCm, widthCm, heightCm)

val VehicleClass.label: String
    @Composable get() = stringResource(
        when (this) {
            VehicleClass.MOTORCYCLE -> Res.string.class_motorcycle
            VehicleClass.CAR -> Res.string.class_car
            VehicleClass.SUV -> Res.string.class_suv
            VehicleClass.PICKUP -> Res.string.class_pickup
            VehicleClass.VAN -> Res.string.class_van
        },
    )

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
    @Composable get() = stringResource(
        when (this) {
            JobStatus.OPEN -> Res.string.job_open
            JobStatus.DECLINED -> Res.string.job_declined
            JobStatus.ACCEPTED -> Res.string.job_accepted
            JobStatus.EN_ROUTE -> Res.string.job_en_route
            JobStatus.AT_PICKUP -> Res.string.job_at_pickup
            JobStatus.LOADED -> Res.string.job_loaded
            JobStatus.IN_TRANSIT -> Res.string.job_in_transit
            JobStatus.ARRIVED -> Res.string.job_arrived
            JobStatus.DELIVERED -> Res.string.job_delivered
            JobStatus.CANCELLED -> Res.string.job_cancelled
            JobStatus.EXPIRED -> Res.string.job_expired
        },
    )

/** Where from and where to, said once if that is the same. A place kept from the viewer may have no name at all. */
val Job.routeLabel: String
    @Composable get() {
        val from = request.pickup.name.ifEmpty { stringResource(Res.string.pickup_hidden) }
        val to = request.dropoff.name.ifEmpty { stringResource(Res.string.dropoff_hidden) }
        return if (from == to) stringResource(Res.string.within_town, from) else "$from → $to"
    }

val Availability.label: String
    @Composable get() = stringResource(
        when (this) {
            Availability.AVAILABLE -> Res.string.availability_available
            Availability.ON_JOB -> Res.string.availability_on_job
            Availability.NOT_AVAILABLE -> Res.string.availability_not_available
        },
    )
