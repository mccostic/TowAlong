package com.towalong.app.firebase

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Router
import com.towalong.app.data.Telemetry
import com.towalong.app.data.TripRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow

/**
 * Everything the app takes from Firebase. Create it only once Firebase has started.
 * [router] finds the road a listed truck will drive, and [places] names the area a pick-up is in.
 */
class FirebaseBackend(router: Router, places: PlaceSearch, clock: Clock) {
    val telemetry: Telemetry = telemetrySdk()

    private val authSdk = authSdk()
    private val documents = documentSdk()
    private val devices = DeviceRegistry(authSdk, documents, messagingSdk(), telemetry)

    val auth: AuthRepository = FirebaseAuthRepository(authSdk, telemetry, devices)
    val profiles: ProfileRepository = FirebaseProfileRepository(authSdk, documents, fileSdk(), telemetry)

    val trips: TripRepository = FirebaseTripRepository(authSdk, documents, telemetry, router, clock)
    val jobs: JobRepository = FirebaseJobRepository(authSdk, documents, fileSdk(), places, telemetry, clock)

    /** Keeps this phone's push token on the signed-in account. Never returns. */
    suspend fun keepDeviceRegistered(language: Flow<String>) = devices.keepRegistered(language)
}
