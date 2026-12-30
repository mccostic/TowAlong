package com.towalong.app.maps

import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongIcon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.mapbox.geojson.Point
import com.mapbox.maps.extension.compose.MapEffect
import com.mapbox.maps.extension.compose.MapboxMap
import com.mapbox.maps.extension.compose.animation.viewport.rememberMapViewportState
import com.mapbox.maps.ViewAnnotationAnchor
import com.mapbox.maps.extension.compose.MapboxMapComposable
import com.mapbox.maps.extension.compose.annotation.ViewAnnotation
import com.mapbox.maps.extension.style.layers.properties.generated.LineJoin
import com.mapbox.maps.viewannotation.annotationAnchor
import com.mapbox.maps.viewannotation.geometry
import com.mapbox.maps.viewannotation.viewAnnotationOptions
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
internal actual fun NativeMap(scene: MapScene, onCenter: (LatLng) -> Unit, modifier: Modifier, route: RouteDrawing, onReady: () -> Unit, onPin: (String) -> Unit) {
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
    val accent: Color = TowAlong.colors.route
    val ready = rememberUpdatedState(onReady)
    val ink: Color = TowAlong.colors.content
    val paper: Color = TowAlong.colors.background
    MapboxMap(modifier, mapViewportState = viewport) {
        MapEffect(Unit) { view -> view.mapboxMap.subscribeMapLoaded { ready.value() } }
        if (route.area.size > 1) {
            PolylineAnnotation(route.area.map { it.point() }) {
                lineColor = accent
                lineWidth = 2.0
                lineEmissiveStrength = 1.0
                lineJoin = LineJoin.ROUND
            }
        }
        route.pins.forEach { pin -> key(pin.id) { LabelPin(pin, accent, ink, paper) { onPin(pin.id) } } }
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
    }
}

/** A lettered pin standing on [at], in the colours of its field on the route form. */
// ViewAnnotation takes ordinary composables, but does not say so, as with MapboxMap above.
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
@MapboxMapComposable
private fun Pin(at: LatLng, letter: String, fill: Color, onFill: Color) {
    ViewAnnotation(
        viewAnnotationOptions {
            geometry(at.point())
            annotationAnchor { anchor(ViewAnnotationAnchor.BOTTOM) }
            allowOverlap(true)
        },
    ) {
        Column(
            Modifier.semantics { contentDescription = if (letter == "A") "Pick-up" else "Drop-off" },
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

/** A car with where it is, standing on the spot; or "you", hanging below yours. */
@Suppress("COMPOSE_APPLIER_CALL_MISMATCH")
@Composable
@MapboxMapComposable
private fun LabelPin(pin: MapPin, accent: Color, ink: Color, paper: Color, onClick: () -> Unit) {
    val mine = pin.id.isEmpty()
    val fill = when {
        mine -> ink
        pin.selected -> accent
        else -> paper
    }
    val onFill = when {
        mine -> paper
        pin.selected -> Color.White
        else -> ink
    }
    val shape = RoundedCornerShape(18.dp)
    ViewAnnotation(
        viewAnnotationOptions {
            geometry(pin.at.point())
            annotationAnchor { anchor(if (mine) ViewAnnotationAnchor.TOP else ViewAnnotationAnchor.BOTTOM) }
            allowOverlap(true)
            selected(pin.selected)
        },
    ) {
        Column(Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
            val stem = @Composable { Box(Modifier.size(width = 3.dp, height = 8.dp).background(accent)) }
            if (mine) stem()
            Row(
                Modifier.background(fill, shape).border(2.dp, accent, shape).padding(horizontal = 10.dp, vertical = 6.dp),
                Arrangement.spacedBy(6.dp),
                Alignment.CenterVertically,
            ) {
                if (!mine) TowAlongIcon(TowAlongIcons.Car, null, size = 20.dp, tint = onFill)
                Column {
                    TowAlongText(pin.label, Modifier.widthIn(max = 160.dp), role = TextRole.Label, color = onFill, maxLines = 1)
                    if (pin.detail.isNotEmpty()) TowAlongText(pin.detail, role = TextRole.Caption, color = onFill)
                }
            }
            if (!mine) stem()
        }
    }
}
