package com.towalong.app.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.accept
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/** As much of one message as is logged: about a screenful. */
private const val LOGGED_CHARS = 4_000

// A long route's reply is hundreds of thousands of characters, and writing it all out, on the main thread, stalls the app.
private fun shortened(message: String): String = if (message.length <= LOGGED_CHARS) {
    message
} else {
    message.take(LOGGED_CHARS) + "\n… ${message.length - LOGGED_CHARS} more characters not logged"
}

/**
 * Builds the app's HTTP client. With [logRequests], every request and reply is written to [logger]. [extras] adds
 * anything else, such as a debug build's inspector.
 */
class HttpClientFactory(
    private val logger: AppLogger,
    private val logRequests: Boolean,
    private val extras: HttpClientConfig<*>.() -> Unit = {},
) {

    /** Uses the platform's own engine; tests pass their own. */
    fun create(engine: HttpClientEngine? = null): HttpClient =
        if (engine == null) HttpClient { configure() } else HttpClient(engine) { configure() }

    private fun HttpClientConfig<*>.configure() {
        extras()
        // A refused request throws, and safeApiCall turns that into a value.
        expectSuccess = true
        defaultRequest { accept(ContentType.Application.Json) }
        install(ContentNegotiation) {
            val format = Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            }
            json(format)
            // Some services, vPIC's vehicle specifications among them, still label JSON the old way.
            json(format, ContentType("text", "json"))
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 30_000
        }
        // Bodies hold places and, one day, personal details, so release builds log no traffic at all.
        if (logRequests) {
            install(Logging) {
                logger = object : Logger {
                    override fun log(message: String) = this@HttpClientFactory.logger.debug("Http", redact(shortened(message)))
                }
                level = LogLevel.ALL
                sanitizeHeader { it == HttpHeaders.Authorization || it == "X-Goog-Api-Key" }
            }
        }
    }
}
