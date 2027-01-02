package com.towalong.app.maps

import androidx.compose.ui.text.intl.Locale
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.data.Router
import com.towalong.app.data.Trip
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.model.distanceKmTo
import com.towalong.app.network.AppLogger
import com.towalong.app.network.safeApiCall
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.encodeURLPathPart
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.getString
import towalong.core.designsystem.generated.resources.*

private const val PLACES = "https://places.googleapis.com/v1"
private const val GEOCODE = "https://maps.googleapis.com/maps/api/geocode/json"
private const val ROUTES = "https://routes.googleapis.com/directions/v2:computeRoutes"
private const val MATRIX = "https://routes.googleapis.com/distanceMatrix/v2:computeRouteMatrix"
private const val KEY = "X-Goog-Api-Key"
private const val FIELDS = "X-Goog-FieldMask"

/** Google's Places (New), Geocoding and Routes APIs over HTTP. */
@OptIn(ExperimentalUuidApi::class)
class GoogleMapsServices(private val http: HttpClient, private val logger: AppLogger, private val key: String) :
    PlaceSearch,
    Router {

    private fun language() = if (Locale.current.language == "fr") "fr" else "en"

    // Google bills a run of keystrokes and the choice that ends it as one "session".
    private var session = Uuid.random().toString()

    override suspend fun suggest(query: String, near: LatLng?): Outcome<List<PlaceSuggestion>> = safeApiCall("Maps", logger) {
        val found = http.post("$PLACES/places:autocomplete") {
            header(KEY, key)
            contentType(ContentType.Application.Json)
            val here = near?.let { GooglePoint(it.lat, it.lng) }
            setBody(
                Autocomplete(
                    input = query,
                    sessionToken = session,
                    includedRegionCodes = listOf("ca", "us"),
                    languageCode = language(),
                    locationBias = here?.let { Bias(Circle(it, 50_000.0)) },
                    // Without an origin the results come back with no distances.
                    origin = here,
                ),
            )
        }.body<Predictions>()
        found.suggestions.mapNotNull { it.placePrediction }.take(6).map {
            PlaceSuggestion(
                it.placeId,
                it.structuredFormat.mainText.text,
                it.structuredFormat.secondaryText?.text.orEmpty(),
                it.distanceMeters?.let { m -> m / 1000.0 },
            )
        }
    }

    override suspend fun resolve(suggestion: PlaceSuggestion): Outcome<Place> = safeApiCall("Maps", logger) {
        val found = http.get("$PLACES/places/${suggestion.id.encodeURLPathPart()}") {
            header(KEY, key)
            header(FIELDS, "location,addressComponents")
            parameter("sessionToken", session)
            parameter("languageCode", language())
        }.body<PlaceDetails>()
        session = Uuid.random().toString()
        val city = townOf(found.addressComponents, { it.types }, { it.longText })
        val postcode = found.addressComponents.firstOrNull { "postal_code" in it.types }?.longText.orEmpty()
        Place(suggestion.name, LatLng(found.location.latitude, found.location.longitude), city, postcode)
    }

    override suspend fun placeAt(location: LatLng): Outcome<Place> = safeApiCall("Maps", logger) {
        val found = http.get(GEOCODE) {
            parameter("latlng", "${location.lat},${location.lng}")
            parameter("language", language())
            parameter("key", key)
        }.body<Geocoded>()
        // A refused key still answers 200, and says so here.
        check(found.status == "OK" || found.status == "ZERO_RESULTS") { "Geocoding said ${found.status}" }
        // The point stays exactly where the phone or pin was; only the name comes from Google.
        val name = found.results.firstOrNull()?.formattedAddress?.substringBefore(',')
        val city = townOf(found.results.firstOrNull()?.components.orEmpty(), { it.types }, { it.longName })
        val postcode = found.results.firstOrNull()?.components?.firstOrNull { "postal_code" in it.types }?.longName.orEmpty()
        Place(name ?: getString(Res.string.dropped_pin), location, city, postcode)
    }

    override suspend fun route(from: Place, to: Place): Outcome<List<LatLng>> =
        directions(from, to, "OVERVIEW", "TRAFFIC_UNAWARE") { it.points() }

    override suspend fun path(from: Place, to: Place): Outcome<List<LatLng>> =
        directions(from, to, "HIGH_QUALITY", "TRAFFIC_UNAWARE") { it.points() }

    // The time allows for the traffic there is now.
    override suspend fun trip(from: Place, to: Place): Outcome<Trip> = directions(from, to, "HIGH_QUALITY", "TRAFFIC_AWARE") {
        Trip(it.points(), seconds(it.duration))
    }

    // Only the time is asked for, and without today's traffic, which is the cheaper kind of request.
    override suspend fun drivingTime(stops: List<LatLng>): Outcome<Duration> {
        val found = safeApiCall("Maps", logger) {
            http.post(ROUTES) {
                header(KEY, key)
                header(FIELDS, "routes.duration")
                contentType(ContentType.Application.Json)
                setBody(
                    TimeRequest(
                        origin = Waypoint.at(stops.first()),
                        destination = Waypoint.at(stops.last()),
                        intermediates = stops.drop(1).dropLast(1).map { Waypoint.at(it) },
                        travelMode = "DRIVE",
                        routingPreference = "TRAFFIC_UNAWARE",
                    ),
                )
            }.body<Times>()
        }
        return when (found) {
            is Outcome.Failure -> found

            is Outcome.Success -> found.value.routes.firstOrNull()?.let { Outcome.Success(seconds(it.duration)) }
                ?: Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE))
        }
    }

    override suspend fun distances(from: List<LatLng>, to: List<LatLng>): Outcome<List<List<Double>>> {
        val found = safeApiCall("Maps", logger) {
            http.post(MATRIX) {
                header(KEY, key)
                header(FIELDS, "originIndex,destinationIndex,distanceMeters")
                contentType(ContentType.Application.Json)
                setBody(MatrixRequest(from.map { MatrixEnd(Waypoint.at(it)) }, to.map { MatrixEnd(Waypoint.at(it)) }, "DRIVE"))
            }.body<List<Element>>()
        }
        return when (found) {
            is Outcome.Failure -> found

            // One with no road to it is measured straight instead, as is one from a place to itself.
            is Outcome.Success -> Outcome.Success(
                from.mapIndexed { i, a ->
                    to.mapIndexed { j, b ->
                        found.value.firstOrNull { it.originIndex == i && it.destinationIndex == j }?.distanceMeters
                            ?.let { it / 1000 } ?: a.distanceKmTo(b)
                    }
                },
            )
        }
    }

    private fun seconds(text: String): Duration = (text.removeSuffix("s").toDoubleOrNull() ?: 0.0).seconds

    private suspend fun <T> directions(from: Place, to: Place, quality: String, traffic: String, read: (GoogleRoad) -> T): Outcome<T> {
        val found = safeApiCall("Maps", logger) {
            http.post(ROUTES) {
                header(KEY, key)
                header(FIELDS, "routes.duration,routes.polyline")
                contentType(ContentType.Application.Json)
                setBody(
                    RouteRequest(
                        origin = Waypoint.at(from.location),
                        destination = Waypoint.at(to.location),
                        travelMode = "DRIVE",
                        routingPreference = traffic,
                        polylineQuality = quality,
                        polylineEncoding = "GEO_JSON_LINESTRING",
                    ),
                )
            }.body<Roads>()
        }
        return when (found) {
            is Outcome.Failure -> found

            is Outcome.Success -> {
                val road = found.value.routes.firstOrNull()
                    ?: return Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE))
                Outcome.Success(read(road))
            }
        }
    }
}

/** What Google may call the town of an address, the likeliest first. Countryside often has no "locality". */
private val TOWN_TYPES = listOf("locality", "postal_town", "administrative_area_level_3", "administrative_area_level_2")

/** The town among an address's parts, or nothing if none of them is one. */
private fun <T> townOf(parts: List<T>, types: (T) -> List<String>, name: (T) -> String): String =
    TOWN_TYPES.firstNotNullOfOrNull { type -> parts.firstOrNull { type in types(it) } }?.let(name).orEmpty()

@Serializable
private data class GooglePoint(val latitude: Double, val longitude: Double)

@Serializable
private data class Circle(val center: GooglePoint, val radius: Double)

@Serializable
private data class Bias(val circle: Circle)

@Serializable
private data class Autocomplete(
    val input: String,
    val sessionToken: String,
    val includedRegionCodes: List<String>,
    val languageCode: String,
    val locationBias: Bias? = null,
    val origin: GooglePoint? = null,
)

@Serializable
private data class Predictions(val suggestions: List<Prediction> = emptyList())

@Serializable
private data class Prediction(val placePrediction: PlacePrediction? = null)

@Serializable
private data class PlacePrediction(val placeId: String, val structuredFormat: Wording, val distanceMeters: Int? = null)

@Serializable
private data class Wording(val mainText: Text, val secondaryText: Text? = null)

@Serializable
private data class Text(val text: String)

@Serializable
private data class PlaceDetails(val location: GooglePoint, val addressComponents: List<Component> = emptyList())

@Serializable
private data class Component(val longText: String = "", val types: List<String> = emptyList())

@Serializable
private data class Geocoded(val status: String, val results: List<Address> = emptyList())

@Serializable
private data class Address(
    @kotlinx.serialization.SerialName("formatted_address") val formattedAddress: String,
    @kotlinx.serialization.SerialName("address_components") val components: List<GeocodedComponent> = emptyList(),
)

@Serializable
private data class GeocodedComponent(
    @kotlinx.serialization.SerialName("long_name") val longName: String = "",
    val types: List<String> = emptyList(),
)

@Serializable
private data class Waypoint(val location: Location) {
    @Serializable
    data class Location(val latLng: GooglePoint)

    companion object {
        fun at(point: LatLng) = Waypoint(Location(GooglePoint(point.lat, point.lng)))
    }
}

@Serializable
private data class RouteRequest(
    val origin: Waypoint,
    val destination: Waypoint,
    val travelMode: String,
    val routingPreference: String,
    val polylineQuality: String,
    val polylineEncoding: String,
)

@Serializable
private data class TimeRequest(
    val origin: Waypoint,
    val destination: Waypoint,
    val intermediates: List<Waypoint>,
    val travelMode: String,
    val routingPreference: String,
)

@Serializable
private data class Times(val routes: List<Time> = emptyList())

@Serializable
private data class Time(
    /** Such as "1234s". */
    val duration: String = "0s",
)

@Serializable
private data class Roads(val routes: List<GoogleRoad> = emptyList())

@Serializable
private data class GoogleRoad(
    val polyline: Shape,
    /** Such as "1234s". */
    val duration: String = "0s",
) {
    fun points() = polyline.geoJsonLinestring.coordinates.map { (lng, lat) -> LatLng(lat, lng) }
}

@Serializable
private data class Shape(val geoJsonLinestring: LineCoordinates)

@Serializable
private data class LineCoordinates(val coordinates: List<List<Double>>)

@Serializable
private data class MatrixEnd(val waypoint: Waypoint)

@Serializable
private data class MatrixRequest(val origins: List<MatrixEnd>, val destinations: List<MatrixEnd>, val travelMode: String)

@Serializable
private data class Element(val originIndex: Int = 0, val destinationIndex: Int = 0, val distanceMeters: Double? = null)
