package com.towalong.app.model

import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLng(val lat: Double, val lng: Double)

/** [city] is the town the place is in, where the maps say: it can be shown to someone who mustn't have the address. */
data class Place(val name: String, val location: LatLng, val city: String = "", val postcode: String = "")

/** The town, where it is known: what to call a place that shouldn't be shown by its address. */
val Place.townOrName: String get() = city.ifEmpty { name }

/** A whole Canadian postal code or US ZIP code: part of one, such as "E3B", won't do. */
private val POSTCODE = Regex("""[A-Z]\d[A-Z] ?\d[A-Z]\d|\d{5}(-\d{4})?""", RegexOption.IGNORE_CASE)

val Place.hasPostcode: Boolean get() = POSTCODE.matches(postcode.trim())

private const val EARTH_RADIUS_KM = 6371.0088
private const val DEGREE_KM = EARTH_RADIUS_KM * PI / 180

/** Great-circle distance in kilometres. */
fun LatLng.distanceKmTo(other: LatLng): Double {
    val dLat = (other.lat - lat) * PI / 180
    val dLng = (other.lng - lng) * PI / 180
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(lat * PI / 180) * cos(other.lat * PI / 180) * sin(dLng / 2) * sin(dLng / 2)
    return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(a)))
}

/** Where a point falls relative to a route: how far off it, and how far along (0 = start, 1 = end). */
data class RouteProjection(val offRouteKm: Double, val fraction: Double)

/**
 * Nearest point of the polyline to [point]. Each segment is flattened around [point], which is accurate
 * to well under a kilometre at provincial distances.
 */
fun List<LatLng>.project(point: LatLng): RouteProjection {
    require(isNotEmpty()) { "A route needs at least one point" }
    if (size == 1) return RouteProjection(first().distanceKmTo(point), 0.0)

    val lengths = zipWithNext { a, b -> a.distanceKmTo(b) }
    val total = lengths.sum()
    val xScale = DEGREE_KM * cos(point.lat * PI / 180)

    var best = RouteProjection(Double.MAX_VALUE, 0.0)
    var travelled = 0.0
    for (i in lengths.indices) {
        val ax = (this[i].lng - point.lng) * xScale
        val ay = (this[i].lat - point.lat) * DEGREE_KM
        val dx = (this[i + 1].lng - this[i].lng) * xScale
        val dy = (this[i + 1].lat - this[i].lat) * DEGREE_KM
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0.0) 0.0 else (-(ax * dx + ay * dy) / lengthSquared).coerceIn(0.0, 1.0)
        val x = ax + t * dx
        val y = ay + t * dy
        val off = sqrt(x * x + y * y)
        if (off < best.offRouteKm) {
            val fraction = if (total == 0.0) 0.0 else (travelled + t * lengths[i]) / total
            best = RouteProjection(off, fraction)
        }
        travelled += lengths[i]
    }
    return best
}

fun List<LatLng>.lengthKm(): Double = zipWithNext { a, b -> a.distanceKmTo(b) }.sum()
