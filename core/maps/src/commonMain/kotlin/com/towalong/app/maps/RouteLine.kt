package com.towalong.app.maps

import com.towalong.app.model.LatLng
import com.towalong.app.model.distanceKmTo

/** What is drawn over the map: the two ends and as much of the road as has been traced so far. */
data class RouteDrawing(
    val pickup: LatLng? = null,
    val dropoff: LatLng? = null,
    val line: List<LatLng> = emptyList(),
)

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
