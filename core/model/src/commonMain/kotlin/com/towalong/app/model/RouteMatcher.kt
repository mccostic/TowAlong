package com.towalong.app.model

import kotlin.math.roundToInt

data class TripMatch(val trip: Trip, val addedMinutes: Int, val pickupOffRouteKm: Double, val dropoffOffRouteKm: Double)

/**
 * The matching rules, run on the customer's phone against the trucks listed in Firestore.
 *
 * A listing counts until its driver stops it or its time is up: the app doesn't guess how far the truck has got.
 * The added time here is a first estimate (straight out and back), which the repository replaces with driving time by road.
 */
object RouteMatcher {
    private const val DETOUR_SPEED_KMH = 60.0

    /** How far off its route a listed truck will go. */
    const val MAX_DETOUR_KM = 20
    fun match(trip: Trip, request: TowRequest): TripMatch? {
        if (!trip.truck.canCarry(request.vehicles)) return null

        val pickup = trip.route.project(request.pickup.location)
        val dropoff = trip.route.project(request.dropoff.location)
        if (pickup.offRouteKm > trip.maxDetourKm || dropoff.offRouteKm > trip.maxDetourKm) return null
        if (pickup.fraction >= dropoff.fraction) return null

        val addedKm = 2 * (pickup.offRouteKm + dropoff.offRouteKm)
        return TripMatch(trip, (addedKm / DETOUR_SPEED_KMH * 60).roundToInt(), pickup.offRouteKm, dropoff.offRouteKm)
    }

    /** Matching trips, least added driving first, then soonest departure. */
    fun rank(trips: List<Trip>, request: TowRequest): List<TripMatch> = trips.mapNotNull { match(it, request) }
        .sortedWith(compareBy<TripMatch> { it.addedMinutes }.thenBy { it.trip.departure })
}
