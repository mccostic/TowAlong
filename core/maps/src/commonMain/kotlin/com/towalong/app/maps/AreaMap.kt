package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.towalong.app.model.LatLng

/** [pins] around [center], framed to take in [radiusKm] without drawing it. [fallback] stands in where there is no map. */
@Composable
fun AreaMap(
    center: LatLng,
    radiusKm: Int,
    pins: List<MapPin>,
    onPin: (String) -> Unit,
    modifier: Modifier = Modifier,
    fallback: @Composable () -> Unit = {},
) {
    if (!isMapAvailable()) return fallback()
    val area = remember(center, radiusKm) { circleAround(center, radiusKm.toDouble()) }
    // Only a new place or distance moves the camera, not the pins coming and going.
    val scene = remember(area) { sceneFor(emptyList(), area) }
    ControlledMap(scene, modifier, RouteDrawing(browsing = true, pins = pins), onPin = onPin)
}
