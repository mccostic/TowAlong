package com.towalong.app.maps

import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class MapboxTest {
    private fun mapbox(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        Mapbox(HttpClient(MockEngine { respond(body, status) }), "pk.test")

    private val moncton = Place("Moncton", LatLng(46.09, -64.78))
    private val fredericton = Place("Fredericton", LatLng(45.96, -66.64))

    @Test
    fun suggestionsAreRead() = runTest {
        val found = mapbox(
            """{"suggestions":[{"mapbox_id":"a1","name":"Champlain Place","full_address":"477 Paul St","x":1}]}""",
        ).suggest("champ")
        val first = (found as Outcome.Success).value.single()
        assertEquals("Champlain Place" to "477 Paul St", first.name to first.detail)
    }

    @Test
    fun routesArriveLongitudeFirstAndAreTurnedRound() = runTest {
        val road = mapbox("""{"routes":[{"geometry":{"coordinates":[[-64.78,46.09],[-66.64,45.96]]}}]}""")
            .route(moncton, fredericton)
        assertEquals(listOf(moncton.location, fredericton.location), (road as Outcome.Success).value)
    }

    @Test
    fun noRoadAndRefusalsAreValues() = runTest {
        assertEquals(
            Outcome.Failure(AppError.Invalid("No driving route between those places")),
            mapbox("""{"routes":[]}""").route(moncton, fredericton),
        )
        assertEquals(
            Outcome.Failure(AppError.Unexpected("Maps returned 401")),
            mapbox("{}", HttpStatusCode.Unauthorized).route(moncton, fredericton),
        )
    }
}
