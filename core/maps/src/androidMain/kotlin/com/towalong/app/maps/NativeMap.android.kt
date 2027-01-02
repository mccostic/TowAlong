package com.towalong.app.maps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mapbox.android.gestures.MoveGestureDetector
import com.mapbox.geojson.LineString
import com.mapbox.geojson.Point
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.ViewAnnotationAnchor
import com.mapbox.maps.dsl.cameraOptions
import com.mapbox.maps.extension.compose.ComposeMapInitOptions
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.MapboxMapComposable
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.ViewAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.mapbox.maps.extension.compose.rememberMapState
import com.mapbox.maps.extension.compose.style.MapStyle
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import com.mapbox.maps.plugin.animation.MapAnimationOptions
import com.mapbox.maps.plugin.gestures.OnMoveListener
import com.mapbox.maps.plugin.gestures.generated.GesturesSettings
import com.mapbox.maps.plugin.gestures.gestures
import com.mapbox.maps.plugin.viewport.data.OverviewViewportStateOptions
import com.mapbox.maps.viewannotation.annotationAnchor
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.LatLng
import org.jetbrains.compose.resources.painterResource
import towalong.core.designsystem.generated.resources.Res
import towalong.core.designsystem.generated.resources.map_car
import towalong.core.designsystem.generated.resources.map_tow_truck

internal actual fun mapEngine(config: MapsConfig): MapEngine = when (config.provider) {
    MapProvider.MAPBOX -> MapboxEngine(config.key != null)
    MapProvider.GOOGLE -> GoogleMapEngine(config.key != null)
}

private class MapboxEngine(override val available: Boolean) : MapEngine {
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
    ) = MapboxView(scene, onCenter, modifier, route, onReady, onPin, camera, onDrag)
}

private fun LatLng.point() = Point.fromLngLat(lng, lat)

// MapboxMap does not mark its content as map content, so the compiler takes the annotations inside it
// for misplaced ones. They are where Mapbox's documentation puts them.
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
private fun MapboxView(
    scene: MapScene,
    onCenter: (LatLng) -> Unit,
    modifier: Modifier,
    route: RouteDrawing,
    onReady: () -> Unit,
    onPin: (String) -> Unit,
    camera: CameraControl,
    onDrag: () -> Unit,
) {
    val viewport = rememberMapViewportState {
        setCameraOptions {
            center(scene.center.point())
            zoom(scene.zoom)
        }
    }
    val density = LocalDensity.current
    LaunchedEffect(scene.center, scene.zoom, scene.fit, scene.request) {
        if (scene.fit.size > 1) {
            // The overview works the zoom out from the size of the map, once it has one.
            val padding = with(density) {
                EdgeInsets(
                    FIT_TOP.dp.toPx().toDouble(),
                    FIT_LEFT.dp.toPx().toDouble(),
                    FIT_BOTTOM.dp.toPx().toDouble(),
                    FIT_RIGHT.dp.toPx().toDouble(),
                )
            }
            viewport.transitionToOverviewState(
                OverviewViewportStateOptions.Builder()
                    .geometry(LineString.fromLngLats(scene.fit.map { it.point() }))
                    .geometryPadding(padding)
                    .maxZoom(CLOSEST_FIT_ZOOM)
                    .build(),
            )
        } else {
            viewport.setCameraOptions {
                center(scene.center.point())
                zoom(scene.zoom)
            }
        }
    }
    // Only the presses not yet acted on.
    val zoomed = remember { intArrayOf(camera.zoomSteps) }
    LaunchedEffect(camera.zoomSteps) {
        val by = camera.zoomSteps - zoomed[0]
        zoomed[0] = camera.zoomSteps
        val now = viewport.cameraState?.zoom
        if (by != 0 && now != null) {
            viewport.easeTo(cameraOptions { zoom(now + by) }, MapAnimationOptions.mapAnimationOptions { duration(250) })
        }
    }
    val followed = remember { booleanArrayOf(false) }
    LaunchedEffect(camera.follow) {
        val at = camera.follow
        if (at != null) {
            val zoom = viewport.cameraState?.zoom
            viewport.setCameraOptions {
                center(at.point())
                if (!followed[0] && zoom != null) zoom(maxOf(zoom, FOLLOW_ZOOM))
            }
        }
        followed[0] = at != null
    }
    val dragged = rememberUpdatedState(onDrag)
    val report = rememberUpdatedState(onCenter)
    LaunchedEffect(viewport) {
        snapshotFlow { viewport.cameraState?.center }.collect { point ->
            if (point != null) report.value(LatLng(point.latitude(), point.longitude()))
        }
    }
    val accent: Color = TowAlong.colors.route
    val ready = rememberUpdatedState(onReady)
    val ink: Color = TowAlong.colors.content
    val paper: Color = TowAlong.colors.background
    // Looking around for cars, the map stays north up, which keeps the vehicles on it pointing right.
    val browsing = route.browsing
    val mapState = rememberMapState {
        if (browsing || route.truck != null) {
            gesturesSettings = GesturesSettings {
                rotateEnabled = false
                pitchEnabled = false
            }
        }
    }
    // Drawn into the app's own window rather than a surface of its own, which is black until its first frame and
    // stays solid while the screen around it changes.
    val pixelRatio = LocalDensity.current.density
    val options = remember(pixelRatio) { ComposeMapInitOptions(pixelRatio, textureView = true) }
    MapboxMap(
        modifier,
        composeMapInitOptions = options,
        mapViewportState = viewport,
        mapState = mapState,
        style = { MapStyle(style = TOWALONG_MAP_STYLE) },
        // A press on the map itself, not on a car, puts away whatever was picked.
        onMapClickListener = {
            if (browsing || route.stops.isNotEmpty()) onPin("")
            false
        },
    ) {
        MapEffect(Unit) { view ->
            view.mapboxMap.subscribeMapLoaded { ready.value() }
            view.gestures.addOnMoveListener(object : OnMoveListener {
                override fun onMoveBegin(detector: MoveGestureDetector) = dragged.value()

                override fun onMove(detector: MoveGestureDetector) = false

                override fun onMoveEnd(detector: MoveGestureDetector) = Unit
            })
        }
        route.pins.forEach { pin -> key(pin.id) { CarPin(pin, accent) { onPin(pin.id) } } }
        if (route.line.size > 1) {
            PolylineAnnotation(route.line.map { it.point() }) {
                lineColor = accent
                lineWidth = 8.0
                // Lit by itself: the map's daylight would otherwise dull it.
                lineEmissiveStrength = 1.0
                lineBorderColor = Color.White
                lineBorderWidth = 3.0
                lineJoin = LineJoin.ROUND
            }
        }
        route.pickup?.let { Pin(it, "A", accent, Color.White) }
        route.dropoff?.let { Pin(it, "B", ink, paper) }
        route.stops.forEachIndexed { index, at -> Pin(at, "${index + 1}", accent, Color.White) { onPin("$index") } }
        route.truck?.let { TruckPin(it, route.truckHeading) }
    }
}

/** A lettered pin standing on [at], in the colours of its field on the route form. */
// ViewAnnotation takes ordinary composables, but does not say so, as with MapboxMap above.
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
@MapboxMapComposable
private fun Pin(at: LatLng, letter: String, fill: Color, onFill: Color, onClick: (() -> Unit)? = null) {
    ViewAnnotation(
        viewAnnotationOptions {
            geometry(at.point())
            annotationAnchor { anchor(ViewAnnotationAnchor.BOTTOM) }
            allowOverlap(true)
        },
    ) {
        Column(
            Modifier.clickable(enabled = onClick != null) { onClick?.invoke() }
                .semantics { contentDescription = pinLabel(letter) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(32.dp).background(fill, CircleShape).border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                TowAlongText(letter, role = TextRole.Label, color = onFill)
            }
            Box(Modifier.size(width = 3.dp, height = 10.dp).background(fill))
        }
    }
}

/** A car centred on its spot and turned to its heading. The one picked has a glow under it. */
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
@MapboxMapComposable
private fun CarPin(pin: MapPin, accent: Color, onClick: () -> Unit) {
    ViewAnnotation(
        viewAnnotationOptions {
            geometry(pin.at.point())
            annotationAnchor { anchor(ViewAnnotationAnchor.CENTER) }
            allowOverlap(true)
            selected(pin.selected)
        },
    ) {
        // A square, so that the car has room to turn.
        Box(
            Modifier.size(62.dp)
                .background(if (pin.selected) accent.copy(alpha = 0.3f) else Color.Transparent, CircleShape)
                .clickable(onClick = onClick)
                .semantics { contentDescription = pin.label },
            contentAlignment = Alignment.Center,
        ) {
            if (pin.tow) {
                Image(painterResource(Res.drawable.map_tow_truck), null, Modifier.size(width = 24.dp, height = 44.dp).rotate(pin.heading))
            } else {
                Image(painterResource(Res.drawable.map_car), null, Modifier.size(width = 32.dp, height = 59.dp).rotate(pin.heading))
            }
        }
    }
}

/** The tow truck being followed, centred on where it is and facing where it is going. */
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
@MapboxMapComposable
private fun TruckPin(at: LatLng, heading: Float) {
    ViewAnnotation(
        viewAnnotationOptions {
            geometry(at.point())
            annotationAnchor { anchor(ViewAnnotationAnchor.CENTER) }
            allowOverlap(true)
            // Above the lettered pins.
            selected(true)
        },
    ) {
        Box(Modifier.size(48.dp).semantics { contentDescription = "Tow truck" }, contentAlignment = Alignment.Center) {
            Image(painterResource(Res.drawable.map_tow_truck), null, Modifier.size(width = 24.dp, height = 44.dp).rotate(heading))
        }
    }
}
