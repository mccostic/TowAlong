package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.towalong.app.model.LatLng

/** False without a token, or where the platform has not supplied a map. */
@Composable
internal expect fun isMapAvailable(): Boolean

/** Mapbox's own view. [scene] moves the camera; [route] is drawn over it and can change without moving it. [onPin] is told the id of a pin pressed, or nothing when the map itself is. [onCenter] reports what is in the middle as the person moves it. */
@Composable
internal expect fun NativeMap(
    scene: MapScene,
    onCenter: (LatLng) -> Unit,
    modifier: Modifier,
    route: RouteDrawing = RouteDrawing(),
    /** Called once the map has drawn itself, which takes a moment. */
    onReady: () -> Unit = {},
    onPin: (String) -> Unit = {},
    camera: CameraControl = CameraControl(),
    /** The person has started dragging the map. */
    onDrag: () -> Unit = {},
)

/** What the person's controls ask of the camera, beyond the scene it was framed on. */
internal data class CameraControl(
    /** Presses of zoom in less presses of zoom out, so far. */
    val zoomSteps: Int = 0,
    /** Kept in the middle as it moves, closing in on it when this starts. */
    val follow: LatLng? = null,
)

/** As close as following starts out: near enough to see the streets the truck is taking. */
internal const val FOLLOW_ZOOM = 15.0
