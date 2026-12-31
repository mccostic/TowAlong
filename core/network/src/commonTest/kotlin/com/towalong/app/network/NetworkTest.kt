package com.towalong.app.network

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException

class NetworkTest {
    private val lines = mutableListOf<String>()
    private val logger = object : AppLogger {
        override fun debug(tag: String, message: String) {
            lines += message
        }

        override fun error(tag: String, message: String) {
            lines += message
        }
    }

    private fun client(status: HttpStatusCode, logRequests: Boolean = true) =
        HttpClientFactory(logger, logRequests).create(MockEngine { respond("{}", status) })

    private suspend fun call(status: HttpStatusCode, logRequests: Boolean = true) =
        safeApiCall("Maps", logger) {
            client(status, logRequests).get("https://example.test/a?access_token=pk.secret&q=x").bodyAsText()
        }

    @Test
    fun requestsAreLoggedWithoutTheirToken() = runTest {
        assertEquals(Outcome.Success("{}"), call(HttpStatusCode.OK))
        assertTrue(lines.any { "access_token=***" in it && "q=x" in it })
        assertFalse(lines.any { "pk.secret" in it })
    }

    @Test
    fun aRefusalIsAValueAndItsLogHasNoTokenEither() = runTest {
        assertEquals(Outcome.Failure(AppError.Unexpected("Maps returned 401")), call(HttpStatusCode.Unauthorized))
        assertFalse(lines.any { "pk.secret" in it })
    }

    @Test
    fun aLongReplyIsCutShortInTheLogButNotForTheCaller() = runTest {
        val body = "x".repeat(100_000)
        val http = HttpClientFactory(logger, logRequests = true).create(MockEngine { respond(body) })

        assertEquals(body, http.get("https://example.test/long").bodyAsText())
        assertTrue(lines.any { "more characters not logged" in it })
        assertTrue(lines.all { it.length < 4_100 })
    }

    @Test
    fun nothingIsLoggedAboutASuccessfulRequestInRelease() = runTest {
        call(HttpStatusCode.OK, logRequests = false)
        assertTrue(lines.isEmpty())
    }

    @Test
    fun noConnectionIsANetworkError() = runTest {
        assertEquals(Outcome.Failure(AppError.Network), safeApiCall("Maps", logger) { throw IOException("offline") })
    }
}
