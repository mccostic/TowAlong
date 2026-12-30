package com.towalong.app.maps

import com.towalong.app.model.LatLng
import com.towalong.app.model.distanceKmTo
import com.towalong.app.model.project

/** Near enough to the road to be on it; a phone's fix wanders this much. */
private const val ON_ROAD_KM = 0.08

/**
 * The way to draw the truck from one reported place to the next: along [road] with its bends when both are on it,
 * otherwise straight across.
 */
internal fun wayBetween(from: LatLng, to: LatLng, road: List<LatLng>): List<LatLng> {
    if (road.size < 2) return listOf(from, to)
    val start = road.project(from)
    val end = road.project(to)
    // Not backwards along the road: a fix that lands behind the last is jitter, or a turn off it.
    if (start.offRouteKm > ON_ROAD_KM || end.offRouteKm > ON_ROAD_KM || end.fraction <= start.fraction) return listOf(from, to)
    // The start is a fraction of the whole road, and of the part up to the end it is a larger one.
    val ahead = road.upTo(end.fraction.toFloat()).after((start.fraction / end.fraction).toFloat())
    return if (ahead.size < 2) listOf(from, to) else ahead
}

/** Where along [way] the truck is after [fraction] of it, and which way it faces. */
internal fun along(way: List<LatLng>, fraction: Float): Pair<LatLng, Float> {
    val travelled = if (fraction <= 0f) listOf(way.first()) else way.upTo(fraction)
    val at = travelled.last()
    // Faces along the stretch it is on; at the very start, along the first.
    val behind = travelled.dropLast(1).lastOrNull { it.distanceKmTo(at) > 0.0005 }
    val heading = behind?.headingTo(at) ?: way.first().headingTo(way.firstOrNull { it.distanceKmTo(at) > 0.0005 } ?: way.last())
    return at to heading
}

/** What is left of the line past [fraction] of it. */
internal fun List<LatLng>.after(fraction: Float): List<LatLng> = asReversed().upTo(1f - fraction).asReversed()

/** The part of [road] still to be driven by a truck at [truck], or all of it when the truck is off it. */
internal fun remaining(road: List<LatLng>, truck: LatLng): List<LatLng> {
    if (road.size < 2) return road
    val here = road.project(truck)
    return if (here.offRouteKm > ON_ROAD_KM) road else road.after(here.fraction.toFloat())
}
