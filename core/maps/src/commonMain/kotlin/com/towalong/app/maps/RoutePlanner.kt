package com.towalong.app.maps

import com.towalong.app.data.JobRepository
import com.towalong.app.data.Router
import com.towalong.app.model.Job
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Stop
import com.towalong.app.model.distanceKmTo
import com.towalong.app.model.inOrderOf
import com.towalong.app.model.stops
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** How far the truck goes before the roads are measured again. */
private const val MOVED_KM = 0.3

/** How much nearer another stop must be to take over as the next one, so that two alike don't keep swapping. */
private const val CLEARLY_KM = 0.3

/**
 * Orders a truck's stops by how far they are by road, and says so when the order changes. One is shared by the
 * screen and by the sharing of the truck's location, so that they can ask as often as they like and agree.
 */
class RoutePlanner(private val router: Router, private val jobs: JobRepository) {
    private val one = Mutex()
    private var order = emptyList<String>()
    private var published = emptyList<String>()
    private var plannedFrom: LatLng? = null
    private var plannedFor = emptySet<String>()

    // Between the stops themselves, which don't move: asked for once.
    private val between = mutableMapOf<Pair<LatLng, LatLng>, Double>()

    /** The `Stop.key`s of what [me] has left for [mine], the truck being at [from]. */
    suspend fun plan(me: String, mine: List<Job>, from: LatLng): List<String> = one.withLock {
        val straight = stops(me, mine, from)
        val keys = straight.map { it.key }.toSet()
        val last = plannedFrom
        if (keys != plannedFor || last == null || from.distanceKmTo(last) >= MOVED_KM) {
            order = byRoad(me, mine, from, straight)
            plannedFrom = from
            plannedFor = keys
        }
        if (order != published && jobs.publishStops(order) is Outcome.Success) published = order
        order
    }

    private suspend fun byRoad(me: String, mine: List<Job>, from: LatLng, straight: List<Stop>): List<String> {
        // Every pick-up and drop-off there still is to be.
        val places = straight.flatMap { listOf(it.place.location, it.job.request.dropoff.location) }.distinct()
        if (places.any { a -> places.any { b -> (a to b) !in between } }) {
            (router.distances(places, places) as? Outcome.Success)?.value?.forEachIndexed { i, row ->
                row.forEachIndexed { j, km -> between[places[i] to places[j]] = km }
            }
        }
        val fromHere = (router.distances(listOf(from), places) as? Outcome.Success)?.value?.firstOrNull()
        fun distance(a: LatLng, b: LatLng): Double = if (a == from) {
            fromHere?.getOrNull(places.indexOf(b)) ?: a.distanceKmTo(b)
        } else {
            between[a to b] ?: a.distanceKmTo(b)
        }
        val found = stops(me, mine, from, ::distance)
        val before = found.inOrderOf(order)
        val swapped = before.isNotEmpty() && before.first().key != found.first().key
        val clearly = swapped &&
            distance(from, found.first().place.location) < distance(from, before.first().place.location) - CLEARLY_KM
        // The order there was stays unless the next stop is clearly another.
        return (if (swapped && !clearly && order.containsAll(found.map { it.key })) before else found).map { it.key }
    }
}
