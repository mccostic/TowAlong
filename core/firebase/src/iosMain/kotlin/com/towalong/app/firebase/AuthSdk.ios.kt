@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import com.towalong.app.model.AppError
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.Foundation.NSError
import swiftPMImport.com.towalong.firebase.FIRAuth

internal actual fun authSdk(): AuthSdk = object : AuthSdk {
    private val auth = FIRAuth.auth()

    override val userId: Flow<String?> = callbackFlow {
        val handle = auth.addAuthStateDidChangeListener { _, user -> trySend(user?.uid()) }
        awaitClose { auth.removeAuthStateDidChangeListener(handle) }
    }
    override val currentUserId: String? get() = auth.currentUser()?.uid()

    override suspend fun signUp(email: String, password: String) {
        awaitCompletion<Any>(::translate) { done ->
            auth.createUserWithEmail(email, password = password) { result, error -> done(result, error) }
        }
    }

    override suspend fun signIn(email: String, password: String) {
        awaitCompletion<Any>(::translate) { done ->
            auth.signInWithEmail(email, password = password) { result, error -> done(result, error) }
        }
    }

    override suspend fun sendPasswordReset(email: String) {
        awaitCompletion<Unit>(::translate) { done ->
            auth.sendPasswordResetWithEmail(email) { error -> done(Unit, error) }
        }
    }

    override fun signOut() {
        auth.signOut(null)
    }
}

/** The numbers are FIRAuthErrorCode values. */
private fun translate(error: NSError) = FirebaseFailure(
    when (error.code.toInt()) {
        17004, 17005, 17009, 17011 -> AuthProblem.WRONG_CREDENTIALS.error
        17007 -> AuthProblem.EMAIL_IN_USE.error
        17008 -> AuthProblem.BAD_EMAIL.error
        17010 -> AuthProblem.TOO_MANY_REQUESTS.error
        17020 -> AppError.Network
        17026 -> AuthProblem.WEAK_PASSWORD.error
        else -> AppError.Unexpected(error.localizedDescription)
    },
)
