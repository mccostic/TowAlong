package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withTimeout

/** The only place SDK exceptions are caught; above this line failures are values. */
internal suspend fun <T> Telemetry.attempt(timeout: Duration = TIMEOUT, block: suspend () -> T): Outcome<T> = try {
    // Firestore waits indefinitely for the server when offline; the person shouldn't.
    Outcome.Success(withTimeout(timeout) { block() })
} catch (e: TimeoutCancellationException) {
    Outcome.Failure(AppError.Network)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Outcome.Failure(report(e))
}

/** A listener as values: a failure is reported and listening starts again. */
internal fun <T> Flow<T>.outcomes(telemetry: Telemetry, retryRefused: Boolean = true): Flow<Outcome<T>> =
    map<T, Outcome<T>> { Outcome.Success(it) }
        .retryWhen { cause, _ ->
            val error = telemetry.report(cause)
            emit(Outcome.Failure(error))
            (retryRefused || error != AppError.NotAllowed).also { if (it) delay(RETRY) }
        }
        // Giving up leaves the failure as the last word, rather than throwing it at whoever is watching.
        .catch { }
        .distinctUntilChanged()

private val RETRY = 5.seconds

internal fun Telemetry.report(cause: Throwable): AppError {
    val error = (cause as? FirebaseFailure)?.error ?: AppError.Unexpected(cause.message)
    // Wrong codes and lost signal are normal; only surprises are worth a report.
    if (error is AppError.Unexpected) error("Firebase: ${error.detail}")
    return error
}

/** The same wording on both platforms, whatever each SDK calls the problem. */
internal enum class AuthProblem(val error: AppError) {
    BAD_PHONE(AppError.Invalid(Problem.BAD_PHONE)),
    WRONG_CODE(AppError.Invalid(Problem.WRONG_CODE)),
    CODE_EXPIRED(AppError.Invalid(Problem.CODE_EXPIRED)),
    TOO_MANY_REQUESTS(AppError.Invalid(Problem.TOO_MANY_REQUESTS)),
    REGION_BLOCKED(AppError.Invalid(Problem.REGION_BLOCKED)),
    TEXTS_NOT_ENABLED(AppError.Invalid(Problem.TEXTS_NOT_ENABLED)),
    SIGN_IN_NOT_SET_UP(AppError.Invalid(Problem.SIGN_IN_NOT_SET_UP)),
    NO_GOOGLE_ACCOUNT(AppError.Invalid(Problem.NO_GOOGLE_ACCOUNT)),
}

private val TIMEOUT = 20.seconds

/** For steps where someone may be solving a check or choosing an account. */
internal val WAITING_FOR_THE_PERSON = 5.minutes
