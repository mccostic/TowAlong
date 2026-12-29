package com.towalong.app.maps

import com.towalong.app.model.LatLng
import kotlin.math.ln
import kotlin.math.max

/** What a map should show. */
data class MapScene(
    val center: LatLng,
    val zoom: Double,
    val markers: List<LatLng> = emptyList(),
    val line: List<LatLng> = emptyList(),
    /** Raise it to move the camera back to a place it has been sent before. */
    val request: Int = 0,
)

private val MONCTON = LatLng(46.0878, -64.7782)

/** Frames [markers] and [line] with some room around them. */
fun sceneFor(markers: List<LatLng>, line: List<LatLng> = emptyList()): MapScene {
    val points = markers + line
    if (points.isEmpty()) return MapScene(MONCTON, 9.0)
    val south = points.minOf { it.lat }
    val north = points.maxOf { it.lat }
    val west = points.minOf { it.lng }
    val east = points.maxOf { it.lng }
    // Each zoom level halves the degrees on screen; a degree of latitude takes more room than one of longitude.
    val span = max(east - west, (north - south) * 1.5)
    val zoom = if (span <= 0.0) 14.0 else (ln(360.0 / span) / ln(2.0) - 0.8).coerceIn(3.0, 14.0)
    return MapScene(LatLng((south + north) / 2, (west + east) / 2), zoom, markers, line)
}
