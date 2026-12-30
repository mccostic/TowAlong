package com.towalong.app.firebase

import kotlinx.coroutines.flow.Flow
import com.towalong.app.data.Telemetry
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withTimeoutOrNull

/** Records which phones an account is signed in on, at `users/{uid}/devices/{token}`, to push to, and in which language. */
internal class DeviceRegistry(
    private val auth: AuthSdk,
    private val documents: DocumentSdk,
    private val messaging: MessagingSdk,
    private val telemetry: Telemetry,
) {
    private var registered: String? = null

    /** Runs for as long as the app does. */
    suspend fun keepRegistered(language: Flow<String>) {
        combine(auth.userId.distinctUntilChanged(), messaging.tokens, language.distinctUntilChanged()) { uid, token, spoken ->
            uid?.let { "users/$it/devices/$token" to spoken }
        }.collectLatest { device ->
            val (path, spoken) = device ?: return@collectLatest
            // Noted before writing: the write only returns once the server has it, and signing out
            // meanwhile must still remove it.
            registered = path
            try {
                documents.set(path, mapOf("platform" to messaging.platform, "language" to spoken))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                telemetry.report(e)
            }
        }
    }

    /** Best effort, and never long enough to hold up signing out. */
    suspend fun forget() {
        val path = registered ?: return
        registered = null
        try {
            withTimeoutOrNull(3.seconds) { documents.delete(path) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            telemetry.report(e)
        }
    }
}
