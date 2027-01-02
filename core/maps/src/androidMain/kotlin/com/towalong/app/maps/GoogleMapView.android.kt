package com.towalong.app.maps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng as GoogleLatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MarkerComposable
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.LatLng
import org.jetbrains.compose.resources.painterResource
import towalong.core.designsystem.generated.resources.Res
import towalong.core.designsystem.generated.resources.map_car
import towalong.core.designsystem.generated.resources.map_tow_truck

/** Google counts zoom from tiles half the size of Mapbox's, which the rest of the app speaks in. */
private const val ZOOM_OFFSET = 1f

private fun Double.google() = toFloat() + ZOOM_OFFSET

private fun LatLng.google() = GoogleLatLng(lat, lng)

internal class GoogleMapEngine(override val available: Boolean) : MapEngine {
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
    ) = GoogleMapView(scene, onCenter, modifier, route, onReady, onPin, camera, onDrag)
}

/** The vehicles seen from above, ready to be drawn into markers. */
private class VehiclePictures(val tow: Painter, val car: Painter)

@Composable
private fun GoogleMapView(
    scene: MapScene,
    onCenter: (LatLng) -> Unit,
    modifier: Modifier,
    route: RouteDrawing,
    onReady: () -> Unit,
    onPin: (String) -> Unit,
    camera: CameraControl,
    onDrag: () -> Unit,
) {
    val position = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(scene.center.google(), scene.zoom.google())
    }
    // The camera can be asked for nothing until the map is there.
    var loaded by remember { mutableStateOf(false) }
    val fitting = scene.fit.size > 1
    LaunchedEffect(loaded, scene.center, scene.zoom, scene.fit, scene.request) {
        if (!loaded) return@LaunchedEffect
        if (fitting) {
            val bounds = LatLngBounds.builder().apply { scene.fit.forEach { include(it.google()) } }.build()
            position.move(CameraUpdateFactory.newLatLngBounds(bounds, 0))
            val closest = CLOSEST_FIT_ZOOM.google()
            if (position.position.zoom > closest) position.move(CameraUpdateFactory.zoomTo(closest))
        } else {
            position.move(CameraUpdateFactory.newLatLngZoom(scene.center.google(), scene.zoom.google()))
        }
    }
    // Only the presses not yet acted on.
    val zoomed = remember { intArrayOf(camera.zoomSteps) }
    LaunchedEffect(camera.zoomSteps) {
        val by = camera.zoomSteps - zoomed[0]
        zoomed[0] = camera.zoomSteps
        if (by != 0 && loaded) position.animate(CameraUpdateFactory.zoomBy(by.toFloat()), 250)
    }
    val followed = remember { booleanArrayOf(false) }
    LaunchedEffect(loaded, camera.follow) {
        val at = camera.follow
        if (at != null && loaded) {
            val now = position.position.zoom
            val zoom = if (followed[0]) now else maxOf(now, FOLLOW_ZOOM.google())
            position.move(CameraUpdateFactory.newLatLngZoom(at.google(), zoom))
        }
        followed[0] = at != null
    }
    Reports(position, onCenter, onDrag)
    // Looking around for cars, the map stays north up, which keeps the vehicles on it pointing right.
    val northUp = route.browsing || route.truck != null
    // Loaded out here, never inside a marker: asked for there, Compose parks the main thread for a picture that
    // only that thread can finish loading, and the app freezes.
    val pictures = VehiclePictures(painterResource(Res.drawable.map_tow_truck), painterResource(Res.drawable.map_car))
    GoogleMap(
        modifier,
        cameraPositionState = position,
        properties = remember { MapProperties(mapStyleOptions = MapStyleOptions(GOOGLE_MAP_STYLE)) },
        uiSettings = MapUiSettings(
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false,
            rotationGesturesEnabled = !northUp,
            tiltGesturesEnabled = !northUp,
        ),
        // Keeps what is fitted clear of the edges and the buttons.
        contentPadding = if (fitting) {
            PaddingValues(start = FIT_LEFT.dp, top = FIT_TOP.dp, end = FIT_RIGHT.dp, bottom = FIT_BOTTOM.dp)
        } else {
            PaddingValues()
        },
        onMapClick = { if (route.browsing || route.stops.isNotEmpty()) onPin("") },
        onMapLoaded = {
            loaded = true
            onReady()
        },
    ) {
        Drawing(route, pictures, onPin)
    }
}

@Composable
private fun Reports(position: CameraPositionState, onCenter: (LatLng) -> Unit, onDrag: () -> Unit) {
    val report = rememberUpdatedState(onCenter)
    val dragged = rememberUpdatedState(onDrag)
    LaunchedEffect(position) {
        snapshotFlow { position.position.target }.collect { report.value(LatLng(it.latitude, it.longitude)) }
    }
    LaunchedEffect(position) {
        snapshotFlow { position.isMoving && position.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE }
            .collect { if (it) dragged.value() }
    }
}

@Composable
@GoogleMapComposable
private fun Drawing(route: RouteDrawing, pictures: VehiclePictures, onPin: (String) -> Unit) {
    val accent: Color = TowAlong.colors.route
    val ink: Color = TowAlong.colors.content
    val paper: Color = TowAlong.colors.background
    if (route.line.size > 1) {
        val points = route.line.map { it.google() }
        // A white line under the coloured one edges it.
        listOf(Color.White to 7.dp, accent to 4.dp).forEachIndexed { i, (color, width) ->
            val pixels = with(androidx.compose.ui.platform.LocalDensity.current) { width.toPx() }
            Polyline(
                points,
                color = color,
                width = pixels,
                zIndex = i.toFloat(),
                jointType = JointType.ROUND,
                startCap = RoundCap(),
                endCap = RoundCap(),
            )
        }
    }
    route.pins.forEach { pin -> key(pin.id) { CarMarker(pin, pictures, accent) { onPin(pin.id) } } }
    route.pickup?.let { LetterMarker(it, "A", accent, Color.White) }
    route.dropoff?.let { LetterMarker(it, "B", ink, paper) }
    route.stops.forEachIndexed { index, at ->
        key(index) { LetterMarker(at, "${index + 1}", accent, Color.White) { onPin("$index") } }
    }
    route.truck?.let { TruckMarker(it, route.truckHeading, pictures.tow) }
}

/** A lettered pin standing on [at], as on the Mapbox map. */
@Composable
@GoogleMapComposable
private fun LetterMarker(at: LatLng, letter: String, fill: Color, onFill: Color, onClick: () -> Unit = {}) {
    MarkerComposable(
        letter,
        fill,
        state = rememberUpdatedMarkerState(at.google()),
        anchor = Offset(0.5f, 1f),
        zIndex = 2f,
        contentDescription = pinLabel(letter),
        onClick = {
            onClick()
            true
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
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

/** A car turned to its heading. The one picked has a glow under it. */
@Composable
@GoogleMapComposable
private fun CarMarker(pin: MapPin, pictures: VehiclePictures, accent: Color, onClick: () -> Unit) {
    MarkerComposable(
        pin.selected, pin.tow,
        state = rememberUpdatedMarkerState(pin.at.google()),
        anchor = Offset(0.5f, 0.5f),
        flat = true,
        rotation = pin.heading,
        zIndex = if (pin.selected) 4f else 3f,
        contentDescription = pin.label,
        onClick = {
            onClick()
            true
        },
    ) {
        Box(
            Modifier.size(62.dp).background(if (pin.selected) accent.copy(alpha = 0.3f) else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (pin.tow) {
                Image(pictures.tow, null, Modifier.size(width = 24.dp, height = 44.dp))
            } else {
                Image(pictures.car, null, Modifier.size(width = 32.dp, height = 59.dp))
            }
        }
    }
}

/** The tow truck being followed, centred on where it is and facing where it is going. */
@Composable
@GoogleMapComposable
private fun TruckMarker(at: LatLng, heading: Float, picture: Painter) {
    MarkerComposable(
        state = rememberUpdatedMarkerState(at.google()),
        anchor = Offset(0.5f, 0.5f),
        flat = true,
        rotation = heading,
        zIndex = 5f,
        contentDescription = "Tow truck",
    ) {
        Image(picture, null, Modifier.size(width = 24.dp, height = 44.dp))
    }
}
