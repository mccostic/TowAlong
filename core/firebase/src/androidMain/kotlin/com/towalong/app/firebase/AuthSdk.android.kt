package com.towalong.app.firebase

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.towalong.app.model.AppError
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

internal actual fun authSdk(): AuthSdk = object : AuthSdk {
    private val auth = FirebaseAuth.getInstance()

    override val userId: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }
    override val currentUserId: String? get() = auth.currentUser?.uid

    override suspend fun signUp(email: String, password: String) {
        translating { auth.createUserWithEmailAndPassword(email, password).await() }
    }

    override suspend fun signIn(email: String, password: String) {
        translating { auth.signInWithEmailAndPassword(email, password).await() }
    }

    override suspend fun sendPasswordReset(email: String) {
        translating { auth.sendPasswordResetEmail(email).await() }
    }

    override fun signOut() = auth.signOut()
}

private suspend fun <T> translating(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    throw FirebaseFailure(
        when (e) {
            // Before "invalid credentials": a weak password is a kind of it.
            is FirebaseAuthWeakPasswordException -> AuthProblem.WEAK_PASSWORD.error
            is FirebaseAuthInvalidCredentialsException -> {
                if (e.errorCode == "ERROR_INVALID_EMAIL") AuthProblem.BAD_EMAIL.error else AuthProblem.WRONG_CREDENTIALS.error
            }
            is FirebaseAuthInvalidUserException -> AuthProblem.WRONG_CREDENTIALS.error
            is FirebaseAuthUserCollisionException -> AuthProblem.EMAIL_IN_USE.error
            is FirebaseTooManyRequestsException -> AuthProblem.TOO_MANY_REQUESTS.error
            is FirebaseNetworkException -> AppError.Network
            else -> AppError.Unexpected(e.message)
        },
    )
}
