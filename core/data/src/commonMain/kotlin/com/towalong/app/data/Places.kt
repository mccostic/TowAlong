package com.towalong.app.data

import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.distanceKmTo
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** [distanceKm] is from where the person is, when that is known. */
data class PlaceSuggestion(val id: String, val name: String, val detail: String = "", val distanceKm: Double? = null)

/** Finding places by typing, or from where the phone is. */
interface PlaceSearch {
    /** Whether places come with their postal codes, so that one can be asked for. */
    val knowsPostcodes: Boolean get() = true

    suspend fun suggest(query: String, near: LatLng? = null): Outcome<List<PlaceSuggestion>>
    suspend fun resolve(suggestion: PlaceSuggestion): Outcome<Place>
    suspend fun placeAt(location: LatLng): Outcome<Place>
}

/** The road a truck would drive, which matching compares pick-ups and drop-offs against. */
interface Router {
    /** The road with few points: enough to measure and match against, and small enough to store. */
    suspend fun route(from: Place, to: Place): Outcome<List<LatLng>>

    /** The road with every bend, for drawing. */
    suspend fun path(from: Place, to: Place): Outcome<List<LatLng>> = route(from, to)

    /** The road to draw and how long it takes to drive. Without traffic to go by, at an ordinary pace. */
    suspend fun trip(from: Place, to: Place): Outcome<Trip> = when (val road = path(from, to)) {
        is Outcome.Success -> Outcome.Success(Trip(road.value, (road.value.lengthKm() / TOWING_KMH).hours))
        is Outcome.Failure -> road
    }

    /**
     * How long it takes to drive through [stops] in turn, at an ordinary time of day. Without roads to go by, it is
     * straight from each to the next at an ordinary pace.
     */
    suspend fun drivingTime(stops: List<LatLng>): Outcome<Duration> = Outcome.Success((stops.lengthKm() / TOWING_KMH).hours)

    /** How far it is by road, in km, from each of [from] (the rows) to each of [to]. Straight without roads to go by. */
    suspend fun distances(from: List<LatLng>, to: List<LatLng>): Outcome<List<List<Double>>> =
        Outcome.Success(from.map { a -> to.map { b -> a.distanceKmTo(b) } })
}

/** A way by road: [path] with every bend, and how long it takes. */
data class Trip(val path: List<LatLng>, val duration: Duration)

fun List<LatLng>.lengthKm(): Double = zipWithNext { a, b -> a.distanceKmTo(b) }.sum()

private const val TOWING_KMH = 60.0

interface DeviceLocation {
    /** Where the phone is now. Ask for permission first. */
    suspend fun current(): Outcome<LatLng>
}

/** The built-in New Brunswick towns, for when there is no maps account configured. */
object TownPlaces : PlaceSearch, Router {
    override val knowsPostcodes = false

    override suspend fun suggest(query: String, near: LatLng?) = Outcome.Success(
        RoadNetwork.towns.filter { it.name.contains(query.trim(), ignoreCase = true) }
            .take(5)
            .map { PlaceSuggestion(it.name, it.name, "New Brunswick", near?.distanceKmTo(it.location)) },
    )

    override suspend fun resolve(suggestion: PlaceSuggestion) = Outcome.Success(RoadNetwork.town(suggestion.id))

    override suspend fun placeAt(location: LatLng) = Outcome.Success(
        Place("Near " + RoadNetwork.towns.minBy { it.location.distanceKmTo(location) }.name, location),
    )

    override suspend fun route(from: Place, to: Place) = Outcome.Success(RoadNetwork.route(from, to))
}
