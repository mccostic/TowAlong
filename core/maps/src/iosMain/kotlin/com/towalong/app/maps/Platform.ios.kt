@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.towalong.app.data.DeviceLocation
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.CoreLocation.kCLLocationAccuracyBestForNavigation
import platform.Foundation.NSBundle
import platform.Foundation.NSError
import platform.darwin.NSObject

/** Set in Configuration/Config.xcconfig and Secrets.xcconfig, and read through Info.plist. */
@Composable
actual fun rememberMapsConfig(): MapsConfig = remember {
    fun text(key: String) = (NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String)?.ifBlank { null }
    when (val provider = MapProvider.named(text("MapProvider"))) {
        MapProvider.MAPBOX -> MapsConfig(provider, text("MBXAccessToken"))
        MapProvider.GOOGLE -> text("GMSApiKey").let { MapsConfig(provider, it, text("GMSServicesKey") ?: it) }
    }
}

/** Less than this is the fix wandering, not the truck moving. */
private const val MOVED_M = 8.0

/** iOS shows its own sign while the location is in use, so [notice] is not needed. */
internal actual fun followLocation(notice: TrackingNotice): Flow<LatLng> = callbackFlow {
    val manager = CLLocationManager()
    val follower = Follower({ trySend(it) }, { close() })
    manager.desiredAccuracy = kCLLocationAccuracyBestForNavigation
    manager.distanceFilter = MOVED_M
    // Needs "location" among UIBackgroundModes in Info.plist.
    manager.allowsBackgroundLocationUpdates = true
    manager.showsBackgroundLocationIndicator = true
    manager.pausesLocationUpdatesAutomatically = false
    manager.delegate = follower
    awaitClose {
        manager.stopUpdatingLocation()
        // Also holds on to the delegate, which the manager does only weakly.
        manager.delegate = null
        follower.stop()
    }
}.flowOn(Dispatchers.Main)

private class Follower(private var moved: ((LatLng) -> Unit)?, private val refused: () -> Unit) :
    NSObject(),
    CLLocationManagerDelegateProtocol {
    fun stop() {
        moved = null
    }

    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> refused()
            else -> manager.startUpdatingLocation()
        }
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val fix = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        moved?.invoke(fix.coordinate.useContents { LatLng(latitude, longitude) })
    }

    // A missed fix is not the end: the next one may come.
    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) = Unit
}

/** iOS asks for permission as part of locating, see below. */
@Composable
internal actual fun rememberWithLocation(action: () -> Unit): () -> Unit = action

internal actual fun deviceLocation(): DeviceLocation = object : DeviceLocation {
    // The manager holds its delegate weakly, and both must outlive the request.
    private var manager: CLLocationManager? = null
    private var delegate: Delegate? = null

    override suspend fun current(): Outcome<LatLng> = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { continuation ->
            val locator = CLLocationManager()
            val receiver = Delegate { if (continuation.isActive) continuation.resume(it) }
            locator.delegate = receiver
            manager = locator
            delegate = receiver
        }
    }
}

private val denied = Outcome.Failure(AppError.Invalid(Problem.LOCATION_DENIED_IN_SETTINGS))

private class Delegate(private val done: (Outcome<LatLng>) -> Unit) :
    NSObject(),
    CLLocationManagerDelegateProtocol {
    // Called once when the delegate is set, and again when the person answers.
    override fun locationManagerDidChangeAuthorization(manager: CLLocationManager) {
        when (manager.authorizationStatus) {
            kCLAuthorizationStatusNotDetermined -> manager.requestWhenInUseAuthorization()
            kCLAuthorizationStatusDenied, kCLAuthorizationStatusRestricted -> done(denied)
            else -> manager.requestLocation()
        }
    }

    override fun locationManager(manager: CLLocationManager, didUpdateLocations: List<*>) {
        val fix = didUpdateLocations.lastOrNull() as? CLLocation ?: return
        done(Outcome.Success(fix.coordinate.useContents { LatLng(latitude, longitude) }))
    }

    override fun locationManager(manager: CLLocationManager, didFailWithError: NSError) {
        done(Outcome.Failure(AppError.Invalid(Problem.LOCATION_UNAVAILABLE)))
    }
}
