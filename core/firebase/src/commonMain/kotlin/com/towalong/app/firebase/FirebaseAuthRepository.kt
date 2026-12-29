package com.towalong.app.firebase

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.Session
import com.towalong.app.model.Outcome
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The SDK keeps the signed-in user on the device (Keychain on iOS), so restarting stays signed in. */
class FirebaseAuthRepository : AuthRepository {
    private val auth get() = Firebase.auth

    override val session: Flow<Session> = auth.authStateChanged
        .map { user -> if (user == null) Session.SignedOut else Session.SignedIn(user.uid) }
        .distinctUntilChanged()

    override suspend fun signUp(email: String, password: String): Outcome<Unit> = attempt {
        auth.createUserWithEmailAndPassword(email.trim(), password)
        Unit
    }

    override suspend fun signIn(email: String, password: String): Outcome<Unit> = attempt {
        auth.signInWithEmailAndPassword(email.trim(), password)
        Unit
    }

    override suspend fun sendPasswordReset(email: String): Outcome<Unit> =
        attempt { auth.sendPasswordResetEmail(email.trim()) }

    override suspend fun signOut(): Outcome<Unit> = attempt { auth.signOut() }
}
