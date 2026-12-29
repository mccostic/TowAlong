package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** The only place SDK exceptions are caught; above this line failures are values. */
internal suspend fun <T> Telemetry.attempt(block: suspend () -> T): Outcome<T> = try {
    // Firestore waits indefinitely for the server when offline; the person shouldn't.
    Outcome.Success(withTimeout(TIMEOUT) { block() })
} catch (e: TimeoutCancellationException) {
    Outcome.Failure(AppError.Network)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Outcome.Failure(report(e))
}

internal fun Telemetry.report(cause: Throwable): AppError {
    val error = (cause as? FirebaseFailure)?.error ?: AppError.Unexpected(cause.message)
    // Wrong passwords and lost signal are normal; only surprises are worth a report.
    if (error is AppError.Unexpected) error("Firebase: ${error.detail}")
    return error
}

/** The same wording on both platforms, whatever each SDK calls the problem. */
internal enum class AuthProblem(val error: AppError) {
    WEAK_PASSWORD(AppError.Invalid("Use a longer password, at least 6 characters")),
    BAD_EMAIL(AppError.Invalid("That email address doesn't look right")),
    WRONG_CREDENTIALS(AppError.Invalid("Wrong email or password")),
    EMAIL_IN_USE(AppError.Invalid("That email already has an account. Sign in instead.")),
    TOO_MANY_REQUESTS(AppError.Invalid("Too many attempts. Wait a while and try again.")),
}

private val TIMEOUT = 20.seconds
