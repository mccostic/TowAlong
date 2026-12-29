package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.VehicleClass
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest

class VpicCatalogTest {
    private val asked = mutableListOf<String>()

    private fun catalog(status: HttpStatusCode = HttpStatusCode.OK, body: (path: String) -> String) =
        VpicCatalog(
            HttpClient(
                MockEngine { request ->
                    val path = request.url.encodedPath
                    asked += path
                    respond(body(path), status)
                },
            ),
        )

    @Test
    fun commonMakesComeFirstAndReadNormally() = runTest {
        val catalog = catalog {
            """{"Count":4,"Results":[{"MakeName":"ALFA ROMEO"},{"MakeName":"BMW"},{"MakeName":"KIA"},{"MakeName":"HONDA"}]}"""
        }
        assertEquals(Outcome.Success(listOf("Honda", "Kia", "BMW", "Alfa Romeo")), catalog.makes(VehicleClass.CAR))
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
            Outcome.Failure(AppError.Unexpected("The vehicle list could not be read")),
            catalog.makes(VehicleClass.CAR),
        )
    }
}
