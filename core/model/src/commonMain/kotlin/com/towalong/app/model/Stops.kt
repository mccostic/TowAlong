package com.towalong.app.model

/** Somewhere a truck with several jobs has to go: to pick a job's vehicles up, or to drop them off. */
data class Stop(val job: Job, val isPickup: Boolean) {
    val place: Place get() = if (isPickup) job.request.pickup else job.request.dropoff

    /** How an order of stops is written down. */
    val key: String get() = job.id + if (isPickup) ":pickup" else ":dropoff"
}

private val Job.awaitsTruck: Boolean
    get() = status == JobStatus.ACCEPTED || status == JobStatus.EN_ROUTE || status == JobStatus.AT_PICKUP

/**
 * The stops [provider] has left for [jobs], always the nearest next, so a drop-off on the way comes before one
 * farther on. A vehicle is dropped off only after it is picked up. [from] is where the truck is, if known.
 * [distance] says how far it is from one place to another, by road where that is known.
 */
fun stops(provider: String, jobs: List<Job>, from: LatLng?, distance: (LatLng, LatLng) -> Double = LatLng::distanceKmTo): List<Stop> {
    val mine = jobs.filter { it.keepsBusy(provider) }
    var at = from ?: (mine.firstOrNull { !it.awaitsTruck } ?: mine.firstOrNull())?.request?.pickup?.location ?: return emptyList()
    val open = mine.map { Stop(it, isPickup = it.awaitsTruck) }.toMutableList()
    return buildList {
        while (open.isNotEmpty()) {
            val next = open.minBy { distance(at, it.place.location) }
            open.remove(next)
            add(next)
            if (next.isPickup) open.add(next.copy(isPickup = false))
            at = next.place.location
        }
    }
}

/** [stops] in the order [planned], a list of [Stop.key]s, if it has them all; as they are if it hasn't. */
fun List<Stop>.inOrderOf(planned: List<String>): List<Stop> = if (all { it.key in planned }) sortedBy { planned.indexOf(it.key) } else this
