package com.towalong.app.maps

import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIconButton
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.towalong.app.data.Router
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

/** The pick-up, the drop-off and the road between them. Nothing until one end is chosen. */
@Composable
fun RoutePreview(from: Place?, to: Place?) {
    if (!isMapAvailable() || (from == null && to == null)) return
    val router: Router = koinInject()
    // Keyed by both ends, so the old road is never drawn to a new place.
    val road by key(from, to) {
        produceState(emptyList<LatLng>()) {
            if (from != null && to != null) {
                val found = router.path(from, to)
                if (found is Outcome.Success) value = found.value.thinned(DRAWN_POINTS)
            }
        }
    }
    // Traced from the pick-up to the drop-off once it is known.
    val traced = remember(road) { Animatable(0f) }
    // Not before the map can be seen, or it is over while the streets are still loading.
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // A map that never finishes loading, offline say, still gets its line.
        delay(MAP_WAIT_MS)
        ready = true
    }
    LaunchedEffect(road, ready) {
        if (ready && road.isNotEmpty()) {
            delay(SETTLE_MS)
            traced.animateTo(1f, tween(TRACE_MS, easing = FastOutSlowInEasing))
        }
    }
    // Framed for the whole road from the start, so the camera holds still while it is traced.
    val scene = remember(from, to, road) {
        val framed = sceneFor(listOfNotNull(from?.location, to?.location), road)
        // Zoomed out a little so the pins, which stand above their places, are not cut off.
        if (from != null && to != null) framed.copy(zoom = framed.zoom - 0.3) else framed
    }
    NativeMap(
        scene, {}, Modifier.fillMaxWidth().height(380.dp),
        RouteDrawing(from?.location, to?.location, road.upTo(traced.value)),
        onReady = { ready = true },
    )
}

private const val TRACE_MS = 2200
private const val SETTLE_MS = 300L
private const val MAP_WAIT_MS = 5000L

/** Plenty for a preview this size, and few enough to redraw on every frame. */
private const val DRAWN_POINTS = 500

/** Full screen: move the map under the pin, check the address, then confirm. */
@Composable
internal fun MapChooser(
    start: LatLng?,
    pin: Place?,
    searching: Boolean,
    onMove: (LatLng) -> Unit,
    onChoose: (LatLng) -> Unit,
    onDismiss: () -> Unit,
) {
    var target by remember { mutableStateOf(start) }
    var recentres by remember { mutableStateOf(0) }
    val scene = remember(target, recentres) {
        sceneFor(listOfNotNull(target)).copy(markers = emptyList(), request = recentres)
    }
    var center by remember { mutableStateOf<LatLng?>(null) }
    var here by remember { mutableStateOf(false) }
    val location = remember { deviceLocation() }
    val findMe = rememberWithLocation { here = true }
    // Start where the person is if that is already allowed; asking waits until they press the button.
    LaunchedEffect(Unit) {
        if (target == null) (location.current() as? Outcome.Success)?.let { target = it.value }
    }
    LaunchedEffect(here) {
        if (!here) return@LaunchedEffect
        (location.current() as? Outcome.Success)?.let {
            target = it.value
            recentres++
        }
        here = false
    }

    TowAlongFullScreen(stringResource(Res.string.choose_on_map), onDismiss) {
        Row(Modifier.padding(horizontal = TowAlong.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            TowAlongIconButton(TowAlongIcons.Back, stringResource(Res.string.back), onDismiss)
            TowAlongText(stringResource(Res.string.choose_on_map), role = TextRole.Title)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            NativeMap(
                scene,
                {
                    center = it
                    onMove(it)
                },
                Modifier.fillMaxSize(),
            )
            // Lifted so that the point of the pin, not its middle, marks the spot.
            TowAlongIcon(
                TowAlongIcons.Pin, null, Modifier.offset(y = -PIN / 2).size(PIN), tint = TowAlong.colors.danger,
            )
            TowAlongIconButton(
                TowAlongIcons.MyLocation, stringResource(Res.string.go_to_my_location), findMe,
                Modifier.align(Alignment.BottomEnd).padding(TowAlong.spacing.md),
                variant = ButtonVariant.Outline,
            )
        }
        Column(Modifier.padding(TowAlong.spacing.lg), Arrangement.spacedBy(TowAlong.spacing.sm)) {
            if (searching) {
                TowAlongLoading { TowAlongSkeletonText(0.8f, TextRole.Subtitle) }
            } else {
                TowAlongText(pin?.name ?: stringResource(Res.string.move_map), role = TextRole.Subtitle, maxLines = 2)
            }
            TowAlongButton(
                stringResource(Res.string.confirm_location), { center?.let(onChoose) }, Modifier.fillMaxWidth(),
                enabled = center != null && !searching,
            )
        }
    }
}

private val PIN = 40.dp
