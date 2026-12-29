package com.towalong.app.model

import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class TripMatch(val trip: Trip, val addedMinutes: Int, val pickupOffRouteKm: Double, val dropoffOffRouteKm: Double)

/**
 * The matching rules. `supabase/migrations` implements the same rules in PostGIS; change both together.
 *
 * Added time is an estimate (straight out and back at [AVERAGE_SPEED_KMH]) until a routing engine can
 * give real driving times.
 */
object RouteMatcher {
    const val AVERAGE_SPEED_KMH = 80.0
    private const val DETOUR_SPEED_KMH = 60.0
    /** How far off its route a listed truck will go. */
    const val MAX_DETOUR_KM = 20
    /** A truck lists itself as it is about to leave, so it isn't counted as moving for this long. */
    val DEPARTURE_GRACE = 30.minutes
    /** A booking for a set time only matches trips leaving within this long of it. */
    val SCHEDULE_WINDOW = 6.hours

    /** How far along its route the truck should be at [now]. */
    fun progress(trip: Trip, now: Instant): Double {
        val duration = (trip.route.lengthKm() / AVERAGE_SPEED_KMH).hours
        if (duration.inWholeSeconds == 0L) return 0.0
        return ((now - trip.departure - DEPARTURE_GRACE) / duration).coerceIn(0.0, 1.0)
    }

    fun match(trip: Trip, request: TowRequest, now: Instant): TripMatch? {
        if (!trip.truck.canCarry(request.vehicle)) return null
        val wanted = request.scheduledFor
        if (wanted != null && (trip.departure - wanted).absoluteValue > SCHEDULE_WINDOW) return null

        val pickup = trip.route.project(request.pickup.location)
        val dropoff = trip.route.project(request.dropoff.location)
        if (pickup.offRouteKm > trip.maxDetourKm || dropoff.offRouteKm > trip.maxDetourKm) return null
        if (pickup.fraction >= dropoff.fraction) return null

        val progress = progress(trip, now)
        if (progress >= 1.0 || pickup.fraction < progress) return null

        val addedKm = 2 * (pickup.offRouteKm + dropoff.offRouteKm)
        return TripMatch(trip, (addedKm / DETOUR_SPEED_KMH * 60).roundToInt(), pickup.offRouteKm, dropoff.offRouteKm)
    }

    /** Matching trips, least added driving first, then soonest departure. */
    fun rank(trips: List<Trip>, request: TowRequest, now: Instant): List<TripMatch> =
        trips.mapNotNull { match(it, request, now) }
            .sortedWith(compareBy<TripMatch> { it.addedMinutes }.thenBy { it.trip.departure })
}
