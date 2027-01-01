package com.towalong.app.maps

import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.model.hasPostcode
import com.towalong.app.network.AppLogger
import com.towalong.app.network.HttpClientFactory
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

private object Silent : AppLogger {
    override fun debug(tag: String, message: String) = Unit
    override fun error(tag: String, message: String) = Unit
}

class GoogleMapsServicesTest {
    private fun google(body: String, status: HttpStatusCode = HttpStatusCode.OK) = run {
        val engine = MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) }
        GoogleMapsServices(HttpClientFactory(Silent, logRequests = false).create(engine), Silent, "test")
    }

    private val moncton = Place("Moncton", LatLng(46.09, -64.78))
    private val fredericton = Place("Fredericton", LatLng(45.96, -66.64))

    @Test
    fun suggestionsAreRead() = runTest {
        val found = google(
            """{"suggestions":[{"placePrediction":{"placeId":"a1","distanceMeters":2400,"structuredFormat":
                {"mainText":{"text":"Champlain Place"},"secondaryText":{"text":"477 Paul St"}}}}]}""",
        ).suggest("champ")
        val first = (found as Outcome.Success).value.single()
        assertEquals("Champlain Place" to "477 Paul St", first.name to first.detail)
        assertEquals(2.4, first.distanceKm)
    }

    @Test
    fun routesArriveLongitudeFirstWithTheirTime() = runTest {
        val body = """{"routes":[{"duration":"5400s","polyline":{"geoJsonLinestring":
            {"coordinates":[[-64.78,46.09],[-66.64,45.96]]}}}]}"""
        val trip = (google(body).trip(moncton, fredericton) as Outcome.Success).value
        assertEquals(listOf(moncton.location, fredericton.location), trip.path)
        assertEquals(90L, trip.duration.inWholeMinutes)
    }

    @Test
    fun aDrivingTimeThroughSeveralStopsIsRead() = runTest {
        val stops = listOf(moncton.location, fredericton.location, moncton.location)
        val time = google("""{"routes":[{"duration":"7260s"}]}""").drivingTime(stops)
        assertEquals(121L, (time as Outcome.Success).value.inWholeMinutes)
    }

    @Test
    fun thePlacePickedCarriesItsTownAndPostalCode() = runTest {
        val found = google(
            """{"addressComponents":[
            {"longText":"787","shortText":"787","types":["street_number"],"languageCode":"en"},
            {"longText":"College Hill","shortText":"College Hill","types":["neighborhood","political"]},
            {"longText":"Fredericton","shortText":"Fredericton","types":["locality","political"]},
            {"longText":"E3B 4G7","shortText":"E3B 4G7","types":["postal_code"]}],
            "location":{"latitude":45.9460997,"longitude":-66.6465265}}""",
        ).resolve(PlaceSuggestion("a1", "787 Windsor Street"))
        val place = (found as Outcome.Success).value
        assertEquals("Fredericton" to "E3B 4G7", place.city to place.postcode)
        assertTrue(place.hasPostcode)
    }

    @Test
    fun theAddressAtASpotCarriesItsTownAndPostalCode() = runTest {
        // No "locality", as out in the country.
        val found = google(
            """{"status":"OK","results":[{"formatted_address":"12 Route 105, Maugerville, NB E3A 8H9, Canada",
            "address_components":[{"long_name":"Sunbury County","types":["administrative_area_level_2","political"]},
            {"long_name":"E3A 8H9","types":["postal_code"]}]}]}""",
        ).placeAt(fredericton.location)
        val place = (found as Outcome.Success).value
        assertEquals("Sunbury County" to "E3A 8H9", place.city to place.postcode)
    }

    @Test
    fun noRoadAndRefusalsAreValues() = runTest {
        assertEquals(
            Outcome.Failure(AppError.Invalid(Problem.NO_ROUTE)),
            google("{}").route(moncton, fredericton),
        )
        assertEquals(
            Outcome.Failure(AppError.Unexpected("Maps returned 403")),
            google("{}", HttpStatusCode.Forbidden).route(moncton, fredericton),
        )
    }
}
