package com.towalong.app.maps

import com.towalong.app.model.LatLng
import com.towalong.app.model.distanceKmTo
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** What is drawn over the map: the two ends and as much of the road as has been traced so far. */
data class RouteDrawing(
    val pickup: LatLng? = null,
    val dropoff: LatLng? = null,
    val line: List<LatLng> = emptyList(),
    /** Looking around for cars, not at one route. */
    val browsing: Boolean = false,
    val pins: List<MapPin> = emptyList(),
    /** Places to call at, numbered in the order given; pressing one reports its place in the list, from 0. */
    val stops: List<LatLng> = emptyList(),
    /** The tow truck being followed, and which way it faces. */
    val truck: LatLng? = null,
    val truckHeading: Float = 0f,
)

/** A car to be fetched, seen from above on the map. */
data class MapPin(
    val id: String,
    val at: LatLng,
    /** Read out in place of the picture. */
    val label: String,
    /** Which way the car is drawn pointing, in degrees clockwise from north. */
    val heading: Float = 0f,
    val selected: Boolean = false,
    /** Drawn as a tow truck rather than a car. */
    val tow: Boolean = false,
)

/** What a lettered or numbered pin is read out as. */
internal fun pinLabel(letter: String): String = when (letter) {
    "A" -> "Pick-up"
    "B" -> "Drop-off"
    else -> "Stop $letter"
}

/** The points [radiusKm] from [center], all the way round and back to the first. */
internal fun circleAround(center: LatLng, radiusKm: Double, points: Int = 72): List<LatLng> {
    val dLat = radiusKm / KM_PER_DEGREE
    // A degree of longitude narrows towards the poles.
    val dLng = dLat / cos(center.lat * PI / 180)
    return List(points + 1) {
        val angle = 2 * PI * (it % points) / points
        LatLng(center.lat + dLat * sin(angle), center.lng + dLng * cos(angle))
    }
}

private const val KM_PER_DEGREE = 111.2

/** The compass direction from here to [other], in degrees clockwise from north. Good for the distances of a tow. */
fun LatLng.headingTo(other: LatLng): Float {
    val east = (other.lng - lng) * cos(lat * PI / 180)
    val north = other.lat - lat
    return ((atan2(east, north) * 180 / PI + 360) % 360).toFloat()
}

/** At most [max] of the points, evenly spread, with both ends kept. */
internal fun List<LatLng>.thinned(max: Int): List<LatLng> =
    if (size <= max) this else List(max) { this[(it.toLong() * (size - 1) / (max - 1)).toInt()] }

/** The first [fraction] of the line by distance, ending part way along a stretch if need be. */
internal fun List<LatLng>.upTo(fraction: Float): List<LatLng> {
    if (size < 2 || fraction >= 1f) return this
    if (fraction <= 0f) return emptyList()
    val lengths = zipWithNext { a, b -> a.distanceKmTo(b) }
    var left = lengths.sum() * fraction
    val traced = mutableListOf(first())
    lengths.forEachIndexed { index, length ->
        val from = this[index]
        val to = this[index + 1]
        if (length >= left) {
            val part = if (length == 0.0) 0.0 else left / length
            traced += LatLng(from.lat + (to.lat - from.lat) * part, from.lng + (to.lng - from.lng) * part)
            return traced
        }
        traced += to
        left -= length
    }
    return traced
}
