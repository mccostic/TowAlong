package com.towalong.app.maps

import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.network.AppLogger
import com.towalong.app.network.HttpClientFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

private object Quiet : AppLogger {
    override fun debug(tag: String, message: String) = Unit
    override fun error(tag: String, message: String) = Unit
}

class MapboxTest {
    private fun mapbox(body: String, status: HttpStatusCode = HttpStatusCode.OK) = run {
        val engine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
        Mapbox(HttpClientFactory(Quiet, logRequests = false).create(engine), Quiet, "pk.test")
    }

    private val moncton = Place("Moncton", LatLng(46.09, -64.78))
    private val fredericton = Place("Fredericton", LatLng(45.96, -66.64))

    @Test
    fun suggestionsAreRead() = runTest {
        val found = mapbox(
            """{"suggestions":[{"mapbox_id":"a1","name":"Champlain Place","full_address":"477 Paul St","distance":2400,"x":1}]}""",
        ).suggest("champ")
        val first = (found as Outcome.Success).value.single()
        assertEquals("Champlain Place" to "477 Paul St", first.name to first.detail)
        assertEquals(2.4, first.distanceKm)
    }

    @Test
    fun routesArriveLongitudeFirstAndAreTurnedRound() = runTest {
        val road = mapbox("""{"routes":[{"geometry":{"coordinates":[[-64.78,46.09],[-66.64,45.96]]}}]}""")
            .route(moncton, fredericton)
        assertEquals(listOf(moncton.location, fredericton.location), (road as Outcome.Success).value)
    }

    @Test
    fun roadDistancesAreReadInKmAndAGapIsMeasuredStraight() = runTest {
        val found = mapbox(
            """{"distances":[[190000,null]]}""",
        ).distances(listOf(moncton.location), listOf(fredericton.location, moncton.location))
        assertEquals(listOf(listOf(190.0, 0.0)), (found as Outcome.Success).value)
    }

    @Test
    fun thePlacePickedCarriesItsTown() = runTest {
        val found = mapbox(
            """{"features":[{"geometry":{"coordinates":[-66.64654,45.946073]},"properties":{"name":"787 Windsor Street",
            "context":{"street":{"name":"Windsor Street"},"place":{"name":"Fredericton"},"district":{"name":"York County"}}}}]}""",
        ).resolve(PlaceSuggestion("a1", "787 Windsor Street"))
        assertEquals("Fredericton", (found as Outcome.Success).value.city)
    }

    @Test
    fun noRoadAndRefusalsAreValues() = runTest {
        assertEquals(
            Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE)),
            mapbox("""{"routes":[]}""").route(moncton, fredericton),
        )
        assertEquals(
            Outcome.Failure(AppError.Unexpected("Maps returned 401")),
            mapbox("{}", HttpStatusCode.Unauthorized).route(moncton, fredericton),
        )
    }
}
