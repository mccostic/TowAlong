package com.towalong.app.firebase

import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import dev.gitlive.firebase.FirebaseNetworkException
import dev.gitlive.firebase.FirebaseTooManyRequestsException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidCredentialsException
import dev.gitlive.firebase.auth.FirebaseAuthInvalidUserException
import dev.gitlive.firebase.auth.FirebaseAuthUserCollisionException
import dev.gitlive.firebase.auth.FirebaseAuthWeakPasswordException
import dev.gitlive.firebase.firestore.FirebaseFirestoreException
import dev.gitlive.firebase.firestore.FirestoreExceptionCode
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout

/** The only place SDK exceptions are caught; above this line failures are values. */
internal suspend fun <T> attempt(block: suspend () -> T): Outcome<T> = try {
    // Firestore waits indefinitely for the server when offline; the person shouldn't.
    Outcome.Success(withTimeout(TIMEOUT) { block() })
} catch (e: TimeoutCancellationException) {
    Outcome.Failure(AppError.Network)
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Outcome.Failure(e.toAppError())
}

private val TIMEOUT = 20.seconds

internal fun Throwable.toAppError(): AppError = when (this) {
    // Before "invalid credentials": on Android a weak password is a kind of it.
    is FirebaseAuthWeakPasswordException -> AppError.Invalid("Use a longer password, at least 6 characters")
    is FirebaseAuthInvalidCredentialsException, is FirebaseAuthInvalidUserException ->
        AppError.Invalid("Wrong email or password")
    is FirebaseAuthUserCollisionException -> AppError.Invalid("That email already has an account. Sign in instead.")
    is FirebaseTooManyRequestsException -> AppError.Invalid("Too many attempts. Wait a while and try again.")
    is FirebaseNetworkException -> AppError.Network
    is FirebaseFirestoreException -> when (code) {
        FirestoreExceptionCode.PERMISSION_DENIED -> AppError.NotAllowed
        FirestoreExceptionCode.UNAVAILABLE -> AppError.Network
        else -> AppError.Unexpected(message)
    }
    else -> AppError.Unexpected(message)
}
