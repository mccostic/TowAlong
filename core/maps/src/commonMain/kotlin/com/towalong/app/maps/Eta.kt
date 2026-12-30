package com.towalong.app.maps

import com.towalong.app.data.Trip
import com.towalong.app.data.lengthKm
import com.towalong.app.model.LatLng
import com.towalong.app.model.project
import kotlin.time.Duration

/** Further than this from the road it was given, the truck has gone another way. */
internal const val OFF_TRIP_KM = 0.15

/** What is still to go. */
internal data class Eta(val time: Duration, val km: Double)

/** How much of [trip] is left to a truck at [truck]: the time in proportion to the road still ahead. */
internal fun etaFor(trip: Trip, truck: LatLng): Eta {
    val whole = trip.path.lengthKm()
    if (whole <= 0) return Eta(Duration.ZERO, 0.0)
    val ahead = remaining(trip.path, truck).lengthKm()
    return Eta(trip.duration * (ahead / whole).coerceIn(0.0, 1.0), ahead)
}

internal fun Trip.isLeftBy(truck: LatLng): Boolean = path.size > 1 && path.project(truck).offRouteKm > OFF_TRIP_KM
