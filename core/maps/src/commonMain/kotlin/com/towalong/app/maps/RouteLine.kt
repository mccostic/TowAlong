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
    /** The edge of the area being looked at. */
    val area: List<LatLng> = emptyList(),
    val pins: List<MapPin> = emptyList(),
)

/**
 * A vehicle on the map, seen from above, with a few words about it. One with an [id] is a car to be fetched, its
 * words below it; one without is the tow truck looking, its words above so the two don't collide.
 */
data class MapPin(
    val id: String,
    val at: LatLng,
    val label: String,
    /** A second, smaller line. */
    val detail: String = "",
    /** Which way the vehicle is drawn pointing, in degrees clockwise from north. */
    val heading: Float = 0f,
    val selected: Boolean = false,
)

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
