package com.towalong.app.model

/**
 * The New Brunswick towns the first version serves, joined the way the highways join them, so a
 * Moncton -> Fredericton trip follows Route 2 and not a straight line. Replace with a routing engine
 * when addresses and dropped pins arrive.
 */
object RoadNetwork {
    private fun town(name: String, lat: Double, lng: Double) = Place(name, LatLng(lat, lng))

    private val sackville = town("Sackville", 45.8979, -64.3683)
    private val moncton = town("Moncton", 46.0878, -64.7782)
    private val shediac = town("Shediac", 46.2198, -64.5411)
    private val bouctouche = town("Bouctouche", 46.4686, -64.7248)
    private val salisbury = town("Salisbury", 46.0360, -65.0470)
    private val petitcodiac = town("Petitcodiac", 45.9333, -65.1667)
    private val sussex = town("Sussex", 45.7225, -65.5065)
    private val saintJohn = town("Saint John", 45.2733, -66.0633)
    private val stStephen = town("St. Stephen", 45.1929, -67.2766)
    private val jemseg = town("Jemseg", 45.8270, -66.1180)
    private val oromocto = town("Oromocto", 45.8487, -66.4790)
    private val fredericton = town("Fredericton", 45.9636, -66.6431)
    private val woodstock = town("Woodstock", 46.1526, -67.5986)
    private val grandFalls = town("Grand Falls", 47.0334, -67.7417)
    private val edmundston = town("Edmundston", 47.3737, -68.3251)
    private val miramichi = town("Miramichi", 47.0290, -65.5019)
    private val bathurst = town("Bathurst", 47.6186, -65.6511)
    private val campbellton = town("Campbellton", 48.0075, -66.6727)

    private val highways = listOf(
        listOf(sackville, moncton, salisbury, jemseg, oromocto, fredericton, woodstock, grandFalls, edmundston),
        listOf(salisbury, petitcodiac, sussex, saintJohn, stStephen),
        listOf(saintJohn, oromocto),
        listOf(sackville, shediac, moncton),
        listOf(shediac, bouctouche, miramichi, bathurst, campbellton),
        listOf(fredericton, miramichi),
    )

    val towns: List<Place> = highways.flatten().distinct().sortedBy { it.name }

    private val neighbours: Map<Place, List<Place>> = highways
        .flatMap { road -> road.zipWithNext().flatMap { (a, b) -> listOf(a to b, b to a) } }
        .groupBy({ it.first }, { it.second })

    fun town(name: String): Place = towns.first { it.name == name }

    /** Shortest road path between two known towns (Dijkstra). Unknown places get a straight line. */
    fun route(from: Place, to: Place): List<LatLng> {
        if (from !in neighbours || to !in neighbours) return listOf(from.location, to.location)

        val distance = mutableMapOf(from to 0.0)
        val previous = mutableMapOf<Place, Place>()
        val unvisited = towns.toMutableSet()
        while (unvisited.isNotEmpty()) {
            val current = unvisited.minBy { distance[it] ?: Double.MAX_VALUE }
            if (current == to) break
            unvisited -= current
            val soFar = distance[current] ?: break
            for (next in neighbours.getValue(current)) {
                val candidate = soFar + current.location.distanceKmTo(next.location)
                if (candidate < (distance[next] ?: Double.MAX_VALUE)) {
                    distance[next] = candidate
                    previous[next] = current
                }
            }
        }
        return generateSequence(to) { previous[it] }.toList().reversed().map { it.location }
    }
}
