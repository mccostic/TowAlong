package com.towalong.app.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.LocationListener
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.towalong.app.data.DeviceLocation
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

private lateinit var appContext: Context

/**
 * The keys are string resources, in files that are not committed. `mapbox_access_token` is Mapbox's own
 * name, and `google_maps_api_key` is the one the manifest reads, so both map views find theirs too.
 */
@SuppressLint("DiscouragedApi")
@Composable
actual fun rememberMapsConfig(): MapsConfig {
    val context = LocalContext.current.applicationContext
    return remember {
        appContext = context
        fun text(name: String): String? {
            val id = context.resources.getIdentifier(name, "string", context.packageName)
            return if (id == 0) null else context.getString(id).ifBlank { null }
        }
        when (val provider = MapProvider.named(text("map_provider"))) {
            MapProvider.MAPBOX -> MapsConfig(provider, text("mapbox_access_token"))

            MapProvider.GOOGLE -> text("google_maps_api_key").let {
                MapsConfig(provider, it, text("google_maps_services_key") ?: it)
            }
        }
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

private const val EVERY_MS = 3000L

/** Less than this is the fix wandering, not the truck moving. */
private const val MOVED_M = 8f

@SuppressLint("MissingPermission")
internal actual fun followLocation(notice: TrackingNotice): Flow<LatLng> = callbackFlow {
    if (!appContext.mayLocate()) {
        close()
        return@callbackFlow
    }
    val client = LocationServices.getFusedLocationProviderClient(appContext)
    val listener = LocationListener { trySend(LatLng(it.latitude, it.longitude)) }
    TrackingService.start(appContext, notice)
    client.requestLocationUpdates(
        LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, EVERY_MS).setMinUpdateDistanceMeters(MOVED_M).build(),
        listener,
        Looper.getMainLooper(),
    )
    awaitClose {
        client.removeLocationUpdates(listener)
        TrackingService.stop(appContext)
    }
}

@Composable
internal actual fun rememberWithLocation(action: () -> Unit): () -> Unit {
    val context = LocalContext.current
    // Either way the action runs: if refused, it is what explains that permission is needed.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { action() }
    return { if (context.mayLocate()) action() else launcher.launch(permissions) }
}
