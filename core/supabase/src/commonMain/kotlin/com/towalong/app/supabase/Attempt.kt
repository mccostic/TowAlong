package com.towalong.app.supabase

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlin.coroutines.cancellation.CancellationException

/** The only place SDK exceptions are caught; above this line failures are values. */
internal suspend fun <T> attempt(block: suspend () -> T): Outcome<T> = try {
    Outcome.Success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: RestException) {
    Outcome.Failure(errorForStatus(e.statusCode, e.error))
} catch (e: HttpRequestTimeoutException) {
    Outcome.Failure(AppError.Network)
} catch (e: HttpRequestException) {
    Outcome.Failure(AppError.Network)
} catch (e: Exception) {
    Outcome.Failure(AppError.Unexpected(e.message))
}
