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
    fun moveCamera(center: LatLng, zoom: Double)
    fun draw(pickup: LatLng?, dropoff: LatLng?, line: List<LatLng>)
    /** The tow truck being followed; none without [at]. */
    fun drawTruck(at: LatLng?, heading: Float)
    fun drawCars(pins: List<MapPin>, browsing: Boolean)
}

interface MapViewProvider {
    /** [style] is the map's style, as JSON. */
    fun makeMap(
        style: String,
        onCenter: (latitude: Double, longitude: Double) -> Unit,
        onReady: () -> Unit,
        onPin: (id: String) -> Unit,
    ): MapViewHandle
}

object NativeMaps {
    var provider: MapViewProvider? = null
}

@Composable
internal actual fun isMapAvailable(): Boolean = NativeMaps.provider != null && rememberMapboxToken() != null

@Composable
internal actual fun NativeMap(scene: MapScene, onCenter: (LatLng) -> Unit, modifier: Modifier, route: RouteDrawing, onReady: () -> Unit, onPin: (String) -> Unit) {
    val provider = NativeMaps.provider ?: return
    val report = rememberUpdatedState(onCenter)
    val ready = rememberUpdatedState(onReady)
    val pressed = rememberUpdatedState(onPin)
    val map = remember {
        provider.makeMap(
            style = TOWALONG_MAP_STYLE,
            onCenter = { latitude, longitude -> report.value(LatLng(latitude, longitude)) },
            onReady = { ready.value() },
            onPin = { pressed.value(it) },
        )
    }
    // Only a new scene moves the camera; redrawing must not undo what the person has panned to.
    val shown = remember { arrayOfNulls<MapScene>(1) }
    val drawn = remember { arrayOfNulls<RouteDrawing>(1) }
    UIKitView(
        factory = { map.view },
        modifier = modifier,
        update = {
            if (shown[0] != scene) {
                shown[0] = scene
                map.moveCamera(scene.center, scene.zoom)
            }
            if (drawn[0] != route) {
                drawn[0] = route
                map.draw(route.pickup, route.dropoff, route.line)
                map.drawCars(route.pins, route.browsing)
                map.drawTruck(route.truck, route.truckHeading)
            }
        },
    )
}
