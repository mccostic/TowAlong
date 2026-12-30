package com.towalong.app.maps

import androidx.compose.runtime.Composable
import com.towalong.app.data.DeviceLocation

/** The public Mapbox token the app was built with, or null. */
@Composable
expect fun rememberMapboxToken(): String?

internal expect fun deviceLocation(): DeviceLocation

/** Stops the screen from sleeping while this is on it. */
@Composable
internal expect fun KeepScreenOn()

/** Returns a function that runs [action] once the app may read the location, asking first if needed. */
@Composable
internal expect fun rememberWithLocation(action: () -> Unit): () -> Unit
