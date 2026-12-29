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

    override suspend fun sendCode(phone: String): Outcome<Unit> =
        telemetry.attempt(WAITING_FOR_THE_PERSON) { auth.sendCode(phone) }

    override suspend fun confirmCode(code: String): Outcome<Unit> = telemetry.attempt {
        auth.confirmCode(code)
        telemetry.event("login", mapOf("method" to "phone"))
    }

    override suspend fun signInWithGoogle(): Outcome<Unit> = telemetry.attempt(WAITING_FOR_THE_PERSON) {
        if (auth.signInWithGoogle()) telemetry.event("login", mapOf("method" to "google"))
    }

    override suspend fun signOut(): Outcome<Unit> = telemetry.attempt {
        // While still signed in: afterwards the rules would not allow it.
        devices.forget()
        auth.signOut()
    }
}
