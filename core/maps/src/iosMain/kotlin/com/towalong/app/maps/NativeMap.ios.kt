@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.towalong.app.model.LatLng
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIView

/*
 * Mapbox's iOS SDK is Swift only, which Kotlin cannot call. The app implements these in Swift and
 * hands them over at launch.
 */

interface MapViewHandle {
    val view: UIView
    fun show(center: LatLng, zoom: Double, markers: List<LatLng>, line: List<LatLng>)
}

interface MapViewProvider {
    fun makeMap(onCenter: (latitude: Double, longitude: Double) -> Unit): MapViewHandle
}

object NativeMaps {
    var provider: MapViewProvider? = null
}

@Composable
internal actual fun isMapAvailable(): Boolean = NativeMaps.provider != null && rememberMapboxToken() != null

@Composable
internal actual fun NativeMap(scene: MapScene, onCenter: (LatLng) -> Unit, modifier: Modifier) {
    val provider = NativeMaps.provider ?: return
    val report = rememberUpdatedState(onCenter)
    val map = remember { provider.makeMap { latitude, longitude -> report.value(LatLng(latitude, longitude)) } }
    // Only a new scene moves the camera; redrawing must not undo what the person has panned to.
    val shown = remember { arrayOfNulls<MapScene>(1) }
    UIKitView(
        factory = { map.view },
        modifier = modifier,
        update = {
            if (shown[0] != scene) {
                shown[0] = scene
                map.show(scene.center, scene.zoom, scene.markers, scene.line)
            }
        },
    )
}
