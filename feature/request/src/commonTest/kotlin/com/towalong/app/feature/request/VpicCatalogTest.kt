package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.VehicleClass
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

class VpicCatalogTest {
    private val asked = mutableListOf<String>()

    private fun catalog(status: HttpStatusCode = HttpStatusCode.OK, body: (path: String) -> String) =
        HttpClientFactory(Quiet, logRequests = false).create(
            MockEngine { request ->
                val path = request.url.encodedPath
                asked += path
                respond(body(path), status, headersOf(HttpHeaders.ContentType, "application/json"))
            },
        ).let { VpicCatalog(it, Quiet) }

    private val makes =
        """{"Count":4,"Results":[{"MakeName":"ALFA ROMEO"},{"MakeName":"BMW"},{"MakeName":"ZIMMER"},{"MakeName":"HONDA"}]}"""

    private fun menu(vararg values: String) =
        values.joinToString(",", """{"menuItem":[""", "]}") { """{"text":"$it","value":"$it"}""" }

    @Test
    fun makesOnSaleComeFirstAndTheRestReadNormally() = runTest {
        val catalog = catalog { path ->
            when {
                path.endsWith("menu/year") -> menu("2028", "2027")
                path.endsWith("menu/make") -> menu("BMW", "Honda", "Lucid")
                else -> makes
            }
        }
        assertEquals(Outcome.Success(listOf("BMW", "Honda", "Alfa Romeo", "Zimmer")), catalog.makes(VehicleClass.CAR))
    }

    @Test
    fun withoutTheSecondServiceTheMakesAreAlphabetical() = runTest {
        val catalog = catalog { path -> if ("menu" in path) "not json" else makes }
        assertEquals(Outcome.Success(listOf("Alfa Romeo", "BMW", "Honda", "Zimmer")), catalog.makes(VehicleClass.CAR))
    }

    @Test
    fun aVanIsLookedUpUnderBothTypesAndOnlyOnce() = runTest {
        val catalog = catalog { path ->
            val model = if (path.endsWith("mpv")) "Sienna" else "Proace"
            """{"Results":[{"Model_Name":"$model"}]}"""
        }
        val expected = Outcome.Success(listOf("Proace", "Sienna"))
        assertEquals(expected, catalog.models("Toyota", VehicleClass.VAN))
        assertEquals(expected, catalog.models("Toyota", VehicleClass.VAN))
        assertEquals(2, asked.size)
    }

    @Test
    fun aServerErrorIsAFailureNotAnEmptyList() = runTest {
        val catalog = catalog(HttpStatusCode.ServiceUnavailable) { "" }
        assertEquals(
            Outcome.Failure(AppError.Unexpected("The vehicle list returned 503")),
            catalog.makes(VehicleClass.CAR),
        )
    }
}
