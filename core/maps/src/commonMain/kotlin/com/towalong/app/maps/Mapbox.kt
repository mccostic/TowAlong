package com.towalong.app.maps

import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.data.Router
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLPathPart
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.io.IOException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val SEARCH = "https://api.mapbox.com/search/searchbox/v1"
private const val DIRECTIONS = "https://api.mapbox.com/directions/v5/mapbox/driving"

/** Mapbox Search Box and Directions over HTTP. [token] is the public `pk.` one. */
@OptIn(ExperimentalUuidApi::class)
class Mapbox(private val http: HttpClient, private val token: String) : PlaceSearch, Router {
    private val json = Json { ignoreUnknownKeys = true }

    // Mapbox bills a run of keystrokes and the choice that ends it as one "session".
    private var session = Uuid.random().toString()

    override suspend fun suggest(query: String, near: LatLng?): Outcome<List<PlaceSuggestion>> =
        fetch<Suggestions, _>("$SEARCH/suggest", {
            parameter("q", query)
            parameter("session_token", session)
            parameter("country", "CA,US")
            parameter("limit", 6)
            if (near != null) parameter("proximity", "${near.lng},${near.lat}")
        }) { found ->
            found.suggestions.map { PlaceSuggestion(it.id, it.name, it.address ?: it.area.orEmpty()) }
        }

    override suspend fun resolve(suggestion: PlaceSuggestion): Outcome<Place> =
        fetch<Features, _>("$SEARCH/retrieve/${suggestion.id.encodeURLPathPart()}", { parameter("session_token", session) }) {
            val (lng, lat) = it.features.first().geometry.coordinates
            session = Uuid.random().toString()
            Place(suggestion.name, LatLng(lat, lng))
        }

    override suspend fun placeAt(location: LatLng): Outcome<Place> =
        fetch<Features, _>("$SEARCH/reverse", {
            parameter("longitude", location.lng)
            parameter("latitude", location.lat)
            parameter("limit", 1)
        }) { found ->
            // The point stays exactly where the phone or pin was; only the name comes from Mapbox.
            Place(found.features.firstOrNull()?.properties?.name ?: "Dropped pin", location)
        }

    override suspend fun route(from: Place, to: Place): Outcome<List<LatLng>> {
        val ends = listOf(from, to).joinToString(";") { "${it.location.lng},${it.location.lat}" }
        return fetch<Directions, _>("$DIRECTIONS/$ends", {
            parameter("geometries", "geojson")
            parameter("overview", "simplified")
        }) { found ->
            val road = found.routes.firstOrNull() ?: throw NoRoad()
            road.geometry.coordinates.map { (lng, lat) -> LatLng(lat, lng) }
        }
    }

    private suspend inline fun <reified R, T> fetch(
        url: String,
        parameters: HttpRequestBuilder.() -> Unit,
        read: (R) -> T,
    ): Outcome<T> = try {
        val response = http.get(url) {
            parameters()
            parameter("access_token", token)
        }
        if (response.status.isSuccess()) {
            Outcome.Success(read(json.decodeFromString<R>(response.bodyAsText())))
        } else {
            // The URL carries the token, so it stays out of the message.
            Outcome.Failure(AppError.Unexpected("Maps returned ${response.status.value}"))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoRoad) {
        Outcome.Failure(AppError.Invalid("No driving route between those places"))
    } catch (e: IOException) {
        Outcome.Failure(AppError.Network)
    } catch (e: Exception) {
        Outcome.Failure(AppError.Unexpected("Maps sent something unreadable"))
    }
}

private class NoRoad : Exception()

@Serializable
private data class Suggestions(val suggestions: List<Suggestion> = emptyList())

@Serializable
private data class Suggestion(
    @SerialName("mapbox_id") val id: String,
    val name: String,
    @SerialName("full_address") val address: String? = null,
    @SerialName("place_formatted") val area: String? = null,
)

@Serializable
private data class Features(val features: List<Feature> = emptyList())

@Serializable
private data class Feature(val geometry: Point, val properties: Properties? = null)

@Serializable
private data class Point(val coordinates: List<Double>)

@Serializable
private data class Properties(val name: String? = null)

@Serializable
private data class Directions(val routes: List<Road> = emptyList())

@Serializable
private data class Road(val geometry: Line)

@Serializable
private data class Line(val coordinates: List<List<Double>>)
