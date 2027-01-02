package com.towalong.app.model

/** Somewhere a truck with several jobs has to go: to pick a job's vehicles up, or to drop them off. */
data class Stop(val job: Job, val isPickup: Boolean) {
    val place: Place get() = if (isPickup) job.request.pickup else job.request.dropoff
}

private val Job.awaitsTruck: Boolean
    get() = status == JobStatus.ACCEPTED || status == JobStatus.EN_ROUTE || status == JobStatus.AT_PICKUP

/**
 * The stops [provider] has left for [jobs], always the nearest next, so a drop-off on the way comes before one
 * farther on. A vehicle is dropped off only after it is picked up. [from] is where the truck is, if known.
 * firebase/functions/busy.js orders them the same way.
 */
fun stops(provider: String, jobs: List<Job>, from: LatLng?): List<Stop> {
    val mine = jobs.filter { it.keepsBusy(provider) }
    var at = from ?: (mine.firstOrNull { !it.awaitsTruck } ?: mine.firstOrNull())?.request?.pickup?.location ?: return emptyList()
    val open = mine.map { Stop(it, isPickup = it.awaitsTruck) }.toMutableList()
    return buildList {
        while (open.isNotEmpty()) {
            val next = open.minBy { at.distanceKmTo(it.place.location) }
            open.remove(next)
            add(next)
            if (next.isPickup) open.add(next.copy(isPickup = false))
            at = next.place.location
        }
    }
}
