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
 * Mapbox's iOS SDK is Swift only, which Kotlin cannot call, and Google's is linked by the app too. The app
 * implements these in Swift for each and hands them over at launch.
 */

interface MapViewHandle {
    val view: UIView
    fun moveCamera(center: LatLng, zoom: Double)

    /** Shows all of [points], keeping clear the margins given, and going no closer than [maxZoom]. */
    fun fit(points: List<LatLng>, top: Double, left: Double, bottom: Double, right: Double, maxZoom: Double)
    fun zoomBy(delta: Double)

    /** Puts [center] in the middle, closing in to at least [zoom] when it is given. */
    fun follow(center: LatLng, zoom: Double)
    fun draw(pickup: LatLng?, dropoff: LatLng?, line: List<LatLng>)

    /** The tow truck being followed; none without [at]. */
    fun drawTruck(at: LatLng?, heading: Float)
    fun drawCars(pins: List<MapPin>, browsing: Boolean)

    /** Numbered pins in the order given; pressing one reports its place in the list, from 0. */
    fun drawStops(stops: List<LatLng>)
}

interface MapViewProvider {
    /** [style] is the map's style, as JSON. */
    fun makeMap(
        style: String,
        onCenter: (latitude: Double, longitude: Double) -> Unit,
        onReady: () -> Unit,
        onPin: (id: String) -> Unit,
        onDrag: () -> Unit,
    ): MapViewHandle
}

object NativeMaps {
    var mapbox: MapViewProvider? = null
    var google: MapViewProvider? = null
}

internal actual fun mapEngine(config: MapsConfig): MapEngine = when (config.provider) {
    MapProvider.MAPBOX -> SwiftMapEngine(NativeMaps.mapbox.takeIf { config.key != null }, TOWALONG_MAP_STYLE)
    MapProvider.GOOGLE -> SwiftMapEngine(NativeMaps.google.takeIf { config.key != null }, GOOGLE_MAP_STYLE)
}

private class SwiftMapEngine(private val provider: MapViewProvider?, private val style: String) : MapEngine {
    override val available get() = provider != null

    @Composable
    override fun Map(
        scene: MapScene,
        onCenter: (LatLng) -> Unit,
        modifier: Modifier,
        route: RouteDrawing,
        onReady: () -> Unit,
        onPin: (String) -> Unit,
        camera: CameraControl,
        onDrag: () -> Unit,
    ) {
        val map = provider ?: return
        SwiftMap(map, style, scene, onCenter, modifier, route, onReady, onPin, camera, onDrag)
    }
}

@Composable
private fun SwiftMap(
    provider: MapViewProvider,
    style: String,
    scene: MapScene,
    onCenter: (LatLng) -> Unit,
    modifier: Modifier,
    route: RouteDrawing,
    onReady: () -> Unit,
    onPin: (String) -> Unit,
    camera: CameraControl,
    onDrag: () -> Unit,
) {
    val report = rememberUpdatedState(onCenter)
    val ready = rememberUpdatedState(onReady)
    val pressed = rememberUpdatedState(onPin)
    val dragged = rememberUpdatedState(onDrag)
    val map = remember {
        provider.makeMap(
            style = style,
            onCenter = { latitude, longitude -> report.value(LatLng(latitude, longitude)) },
            onReady = { ready.value() },
            onPin = { pressed.value(it) },
            onDrag = { dragged.value() },
        )
    }
    // Only a new scene moves the camera; redrawing must not undo what the person has panned to.
    val shown = remember { arrayOfNulls<MapScene>(1) }
    val drawn = remember { arrayOfNulls<RouteDrawing>(1) }
    val zoomed = remember { intArrayOf(camera.zoomSteps) }
    val followed = remember { arrayOfNulls<LatLng>(1) }
    UIKitView(
        factory = { map.view },
        modifier = modifier,
        update = {
            if (shown[0] != scene) {
                shown[0] = scene
                if (scene.fit.size > 1) {
                    map.fit(
                        scene.fit,
                        FIT_TOP.toDouble(),
                        FIT_LEFT.toDouble(),
                        FIT_BOTTOM.toDouble(),
                        FIT_RIGHT.toDouble(),
                        CLOSEST_FIT_ZOOM,
                    )
                } else {
                    map.moveCamera(scene.center, scene.zoom)
                }
            }
            if (drawn[0] != route) {
                drawn[0] = route
                map.draw(route.pickup, route.dropoff, route.line)
                map.drawCars(route.pins, route.browsing)
                map.drawStops(route.stops)
                map.drawTruck(route.truck, route.truckHeading)
            }
            if (zoomed[0] != camera.zoomSteps) {
                map.zoomBy((camera.zoomSteps - zoomed[0]).toDouble())
                zoomed[0] = camera.zoomSteps
            }
            val at = camera.follow
            if (at != followed[0]) {
                // A zoom of nothing leaves it as it is.
                if (at != null) map.follow(at, if (followed[0] == null) FOLLOW_ZOOM else 0.0)
                followed[0] = at
            }
        },
    )
}
