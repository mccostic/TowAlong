package com.towalong.app.maps

import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.DisposableEffect
import com.towalong.app.model.Problem
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.towalong.app.data.DeviceLocation
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.tasks.await

private lateinit var appContext: Context

/** Mapbox's own resource name, so its map view finds the token too. */
@SuppressLint("DiscouragedApi")
@Composable
actual fun rememberMapboxToken(): String? {
    val context = LocalContext.current.applicationContext
    return remember {
        appContext = context
        val id = context.resources.getIdentifier("mapbox_access_token", "string", context.packageName)
        if (id == 0) null else context.getString(id).ifBlank { null }
    }
}

private val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun Context.mayLocate() = permissions.any { checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

internal actual fun deviceLocation(): DeviceLocation = object : DeviceLocation {
    @SuppressLint("MissingPermission")
    override suspend fun current(): Outcome<LatLng> {
        if (!appContext.mayLocate()) return Outcome.Failure(AppError.Invalid(Problem.LOCATION_DENIED))
        return try {
            val fix = LocationServices.getFusedLocationProviderClient(appContext)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .await()
            if (fix == null) {
                Outcome.Failure(AppError.Invalid(Problem.LOCATION_UNAVAILABLE))
            } else {
                Outcome.Success(LatLng(fix.latitude, fix.longitude))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Outcome.Failure(AppError.Unexpected(e.message))
        }
    }
}

@Composable
internal actual fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
internal actual fun rememberWithLocation(action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    // Either way the action runs: if refused, it is what explains that permission is needed.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { action() }
    return { if (context.mayLocate()) action() else launcher.launch(permissions) }
}
