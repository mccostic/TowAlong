package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.towalong.app.data.DeviceLocation
import com.towalong.app.model.LatLng
import kotlinx.coroutines.flow.Flow

internal expect fun deviceLocation(): DeviceLocation

/** Where the phone is, each time it moves, also while the app is in the background. */
internal expect fun followLocation(notice: TrackingNotice): Flow<LatLng>

/** Returns a function that runs [action] once the app may read the location, asking first if needed. */
@Composable
internal expect fun rememberWithLocation(action: () -> Unit): () -> Unit

/** Asks to use the location, once, if the app may not yet. */
@Composable
fun AskToLocate() {
    val ask = rememberWithLocation {}
    LaunchedEffect(Unit) { ask() }
}
