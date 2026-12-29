package com.towalong.app.firebase

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.Session
import com.towalong.app.data.Telemetry
import com.towalong.app.model.Outcome
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/** The SDK keeps the signed-in user on the device (Keychain on iOS), so restarting stays signed in. */
internal class FirebaseAuthRepository(
    private val auth: AuthSdk,
    private val telemetry: Telemetry,
    private val devices: DeviceRegistry,
) : AuthRepository {

    override val session: Flow<Session> = auth.userId
        .distinctUntilChanged()
        .onEach(telemetry::identify)
        .map { if (it == null) Session.SignedOut else Session.SignedIn(it) }

    override suspend fun signUp(email: String, password: String): Outcome<Unit> = telemetry.attempt {
        auth.signUp(email.trim(), password)
        telemetry.event("sign_up", mapOf("method" to "password"))
    }

    override suspend fun signIn(email: String, password: String): Outcome<Unit> = telemetry.attempt {
        auth.signIn(email.trim(), password)
        telemetry.event("login", mapOf("method" to "password"))
    }

    override suspend fun sendPasswordReset(email: String): Outcome<Unit> =
        telemetry.attempt { auth.sendPasswordReset(email.trim()) }

    override suspend fun signOut(): Outcome<Unit> = telemetry.attempt {
        // While still signed in: afterwards the rules would not allow it.
        devices.forget()
        auth.signOut()
    }
}
