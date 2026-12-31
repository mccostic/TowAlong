package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.towalong.app.model.LatLng
import org.koin.compose.koinInject

/** A map as one provider draws it. Koin picks which, from [MapsConfig]. */
internal interface MapEngine {
    /** False without a key, or where the platform has not supplied a map. */
    val available: Boolean

    /** See [NativeMap]. */
    @Composable
    fun Map(
        scene: MapScene,
        onCenter: (LatLng) -> Unit,
        modifier: Modifier,
        route: RouteDrawing,
        onReady: () -> Unit,
        onPin: (String) -> Unit,
        camera: CameraControl,
        onDrag: () -> Unit,
    )
}

internal expect fun mapEngine(config: MapsConfig): MapEngine

@Composable
internal fun isMapAvailable(): Boolean = koinInject<MapEngine>().available

/**
 * The provider's own view. [scene] moves the camera; [route] is drawn over it and can change without moving it.
 * [onPin] is told the id of a pin pressed, or nothing when the map itself is. [onCenter] reports what is in the
 * middle as the person moves it.
 */
@Composable
internal fun NativeMap(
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
) {
    koinInject<MapEngine>().Map(scene, onCenter, modifier, route, onReady, onPin, camera, onDrag)
}

/** What the person's controls ask of the camera, beyond the scene it was framed on. */
internal data class CameraControl(
    /** Presses of zoom in less presses of zoom out, so far. */
    val zoomSteps: Int = 0,
    /** Kept in the middle as it moves, closing in on it when this starts. */
    val follow: LatLng? = null,
)

/** As close as following starts out: near enough to see the streets the truck is taking. */
internal const val FOLLOW_ZOOM = 15.0
