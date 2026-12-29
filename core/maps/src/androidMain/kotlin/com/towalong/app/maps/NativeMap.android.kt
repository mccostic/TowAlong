package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mapbox.geojson.Point
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.extension.compose.annotation.generated.CircleAnnotation
import com.mapbox.maps.extension.compose.annotation.generated.PolylineAnnotation
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.LatLng

@Composable
internal actual fun isMapAvailable(): Boolean = rememberMapboxToken() != null

private fun LatLng.point() = Point.fromLngLat(lng, lat)

// MapboxMap does not mark its content as map content, so the compiler takes the annotations inside it
// for misplaced ones. They are where Mapbox's documentation puts them.
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
internal actual fun NativeMap(scene: MapScene, onCenter: (LatLng) -> Unit, modifier: Modifier) {
    val viewport = rememberMapViewportState {
        setCameraOptions {
            center(scene.center.point())
            zoom(scene.zoom)
        }
    }
    LaunchedEffect(scene.center, scene.zoom, scene.request) {
        viewport.setCameraOptions {
            center(scene.center.point())
            zoom(scene.zoom)
        }
    }
    val report = rememberUpdatedState(onCenter)
    LaunchedEffect(viewport) {
        snapshotFlow { viewport.cameraState?.center }.collect { point ->
            if (point != null) report.value(LatLng(point.latitude(), point.longitude()))
        }
    }
    val accent: Color = TowAlong.colors.primary
    MapboxMap(modifier, mapViewportState = viewport) {
        if (scene.line.size > 1) {
            PolylineAnnotation(scene.line.map { it.point() }) {
                lineColor = accent
                lineWidth = 4.0
            }
        }
        scene.markers.forEach { marker ->
            CircleAnnotation(marker.point()) {
                circleColor = accent
                circleRadius = 8.0
                circleStrokeColor = Color.White
                circleStrokeWidth = 2.0
            }
        }
    }
}
