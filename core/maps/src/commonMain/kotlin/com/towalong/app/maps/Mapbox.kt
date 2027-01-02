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
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLPathPart
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.getString
import towalong.core.designsystem.generated.resources.*

private const val SEARCH = "https://api.mapbox.com/search/searchbox/v1"
private const val DIRECTIONS = "https://api.mapbox.com/directions/v5/mapbox/driving"
private const val MATRIX = "https://api.mapbox.com/directions-matrix/v1/mapbox/driving"

/** As many places as one matrix request takes. */
private const val MATRIX_PLACES = 25

/** Mapbox Search Box and Directions over HTTP. [token] is the public `pk.` one. */
@OptIn(ExperimentalUuidApi::class)
class Mapbox(private val http: HttpClient, private val logger: AppLogger, private val token: String) :
    PlaceSearch,
    Router {

    /** Names and addresses come back in the language the app is being read in. */
    private fun language() = if (Locale.current.language == "fr") "fr" else "en"

    // Mapbox bills a run of keystrokes and the choice that ends it as one "session".
    private var session = Uuid.random().toString()

    override suspend fun suggest(query: String, near: LatLng?): Outcome<List<PlaceSuggestion>> = fetch<Suggestions, _>("$SEARCH/suggest", {
        parameter("q", query)
        parameter("session_token", session)
        parameter("country", "CA,US")
        parameter("language", language())
        parameter("limit", 6)
        if (near != null) {
            parameter("proximity", "${near.lng},${near.lat}")
            // Without an origin the results come back with no distances.
            parameter("origin", "${near.lng},${near.lat}")
        }
    }) { found ->
        found.suggestions.map { PlaceSuggestion(it.id, it.name, it.address ?: it.area.orEmpty(), it.distance?.let { m -> m / 1000 }) }
    }

    override suspend fun resolve(suggestion: PlaceSuggestion): Outcome<Place> =
        fetch<Features, _>("$SEARCH/retrieve/${suggestion.id.encodeURLPathPart()}", {
            parameter("session_token", session)
            parameter("language", language())
        }) {
            val (lng, lat) = it.features.first().geometry.coordinates
            session = Uuid.random().toString()
            val found = it.features.first()
            Place(suggestion.name, LatLng(lat, lng), found.city, found.postcode)
        }

    override suspend fun placeAt(location: LatLng): Outcome<Place> = fetch<Features, _>("$SEARCH/reverse", {
        parameter("longitude", location.lng)
        parameter("latitude", location.lat)
        parameter("limit", 1)
        parameter("language", language())
    }) { found ->
        // The point stays exactly where the phone or pin was; only the name comes from Mapbox.
        val feature = found.features.firstOrNull()
        Place(
            feature?.properties?.name ?: getString(Res.string.dropped_pin),
            location,
            feature?.city.orEmpty(),
            feature?.postcode.orEmpty(),
        )
    }

    override suspend fun route(from: Place, to: Place): Outcome<List<LatLng>> =
        directions(DIRECTIONS, from, to, "simplified") { it.points() }

    override suspend fun path(from: Place, to: Place): Outcome<List<LatLng>> = directions(DIRECTIONS, from, to, "full") { it.points() }

    // The time allows for the traffic there is now.
    override suspend fun trip(from: Place, to: Place): Outcome<Trip> =
        directions("$DIRECTIONS-traffic", from, to, "full") { Trip(it.points(), it.duration.seconds) }

    override suspend fun drivingTime(stops: List<LatLng>): Outcome<Duration> {
        val through = stops.joinToString(";") { "${it.lng},${it.lat}" }
        val found = fetch<RoadTimes, _>("$DIRECTIONS/$through", { parameter("overview", "false") }) { it }
        return when (found) {
            is Outcome.Failure -> found

            is Outcome.Success -> found.value.routes.firstOrNull()?.let { Outcome.Success(it.duration.seconds) }
                ?: Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE))
        }
    }

    override suspend fun distances(from: List<LatLng>, to: List<LatLng>): Outcome<List<List<Double>>> {
        val places = (from + to).distinct()
        if (places.size < 2 || places.size > MATRIX_PLACES) return super.distances(from, to)
        val through = places.joinToString(";") { "${it.lng},${it.lat}" }
        val found = fetch<Matrix, _>("$MATRIX/$through", {
            parameter("sources", from.joinToString(";") { places.indexOf(it).toString() })
            parameter("destinations", to.joinToString(";") { places.indexOf(it).toString() })
            parameter("annotations", "distance")
        }) { it.distances }
        return when (found) {
            is Outcome.Failure -> found

            // No road between two of them leaves a gap, measured straight instead.
            is Outcome.Success -> Outcome.Success(
                from.mapIndexed { i, a ->
                    to.mapIndexed { j, b -> found.value.getOrNull(i)?.getOrNull(j)?.let { it / 1000 } ?: a.distanceKmTo(b) }
                },
            )
        }
    }

    private suspend fun <T> directions(url: String, from: Place, to: Place, overview: String, read: (Road) -> T): Outcome<T> {
        val ends = listOf(from, to).joinToString(";") { "${it.location.lng},${it.location.lat}" }
        val found = fetch<Directions, _>("$url/$ends", {
            parameter("geometries", "geojson")
            parameter("overview", overview)
        }) { it }
        return when (found) {
            is Outcome.Failure -> found

            is Outcome.Success -> {
                val road = found.value.routes.firstOrNull()
                    ?: return Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE))
                Outcome.Success(read(road))
            }
        }
    }

    private suspend inline fun <reified R, T> fetch(
        url: String,
        crossinline parameters: HttpRequestBuilder.() -> Unit,
        crossinline read: suspend (R) -> T,
    ): Outcome<T> = safeApiCall("Maps", logger) {
        read(
            http.get(url) {
                parameters()
                parameter("access_token", token)
            }.body<R>(),
        )
    }
}

@Serializable
private data class Suggestions(val suggestions: List<Suggestion> = emptyList())

@Serializable
private data class Suggestion(
    @SerialName("mapbox_id") val id: String,
    val name: String,
    @SerialName("full_address") val address: String? = null,
    @SerialName("place_formatted") val area: String? = null,
    /** Metres from the origin. */
    val distance: Double? = null,
)

@Serializable
private data class Features(val features: List<Feature> = emptyList())

@Serializable
private data class Feature(val geometry: Point, val properties: Properties? = null) {
    val city: String get() = properties?.context?.let { (it.place ?: it.locality ?: it.district)?.name }.orEmpty()
    val postcode: String get() = properties?.context?.postcode?.name.orEmpty()
}

@Serializable
private data class Point(val coordinates: List<Double>)

@Serializable
private data class Properties(val name: String? = null, val context: Context? = null)

/** What a feature is part of. */
@Serializable
private data class Context(val place: Named? = null, val locality: Named? = null, val district: Named? = null, val postcode: Named? = null)

@Serializable
private data class Named(val name: String? = null)

@Serializable
private data class Matrix(
    /** Metres. */
    val distances: List<List<Double?>> = emptyList(),
)

@Serializable
private data class Directions(val routes: List<Road> = emptyList())

@Serializable
private data class Road(
    val geometry: Line,
    /** Seconds. */
    val duration: Double = 0.0,
) {
    fun points() = geometry.coordinates.map { (lng, lat) -> LatLng(lat, lng) }
}

@Serializable
private data class RoadTimes(val routes: List<RoadTime> = emptyList())

@Serializable
private data class RoadTime(
    /** Seconds. */
    val duration: Double = 0.0,
)

@Serializable
private data class Line(val coordinates: List<List<Double>>)
