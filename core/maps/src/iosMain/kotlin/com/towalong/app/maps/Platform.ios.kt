@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.maps

import platform.UIKit.UIApplication
import androidx.compose.runtime.DisposableEffect
import com.towalong.app.model.Problem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.towalong.app.data.DeviceLocation
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import kotlin.coroutines.resume
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.CoreLocation.CLLocation
import platform.CoreLocation.CLLocationManager
import platform.CoreLocation.CLLocationManagerDelegateProtocol
import platform.CoreLocation.kCLAuthorizationStatusDenied
import platform.CoreLocation.kCLAuthorizationStatusNotDetermined
import platform.CoreLocation.kCLAuthorizationStatusRestricted
import platform.Foundation.NSBundle
import platform.Foundation.NSError
import platform.darwin.NSObject

@Composable
actual fun rememberMapboxToken(): String? = remember {
    (NSBundle.mainBundle.objectForInfoDictionaryKey("MBXAccessToken") as? String)?.ifBlank { null }
}

@Composable
internal actual fun KeepScreenOn() {
    DisposableEffect(Unit) {
        UIApplication.sharedApplication.idleTimerDisabled = true
        onDispose { UIApplication.sharedApplication.idleTimerDisabled = false }
    }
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

private class Delegate(private val done: (Outcome<LatLng>) -> Unit) : NSObject(), CLLocationManagerDelegateProtocol {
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
