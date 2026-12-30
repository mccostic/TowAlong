package com.towalong.app.maps

import kotlinx.coroutines.flow.Flow
import com.towalong.app.model.LatLng
import androidx.compose.runtime.Composable
import com.towalong.app.data.DeviceLocation

/** The public Mapbox token the app was built with, or null. */
@Composable
expect fun rememberMapboxToken(): String?

internal expect fun deviceLocation(): DeviceLocation

/** Where the phone is, each time it moves, also while the app is in the background. */
internal expect fun followLocation(notice: TrackingNotice): Flow<LatLng>

/** Returns a function that runs [action] once the app may read the location, asking first if needed. */
@Composable
internal expect fun rememberWithLocation(action: () -> Unit): () -> Unit
