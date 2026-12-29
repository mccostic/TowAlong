package com.towalong.app.network

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import io.ktor.client.plugins.ResponseException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.io.IOException

/**
 * Runs a request and returns every way it can fail as a value. [service] names what was called, for the
 * message the user may see.
 */
suspend fun <T> safeApiCall(service: String, logger: AppLogger, block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    logger.error("Http", redact("$service failed: $e"))
    Outcome.Failure(
        when (e) {
            is ResponseException -> AppError.Unexpected("$service returned ${e.response.status.value}")
            is IOException -> AppError.Network
            else -> AppError.Unexpected("$service sent something unreadable")
        },
    )
}
