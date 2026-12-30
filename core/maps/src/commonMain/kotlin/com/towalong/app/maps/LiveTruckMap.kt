package com.towalong.app.maps

import towalong.core.designsystem.generated.resources.Res
import towalong.core.designsystem.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.snapshotFlow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.towalong.app.data.Router
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import org.koin.compose.koinInject
import kotlin.time.TimeSource

/**
 * The truck on its way, gliding from each place its phone reports to the next, along the road to where it is
 * going: to the pick-up while [collecting], then on to the drop-off.
 */
@Composable
fun LiveTruckMap(pickup: Place, dropoff: Place, collecting: Boolean, truck: LatLng?) {
    if (!isMapAvailable()) return
    val router: Router = koinInject()
    // Where this leg started: for the way to the pick-up, wherever the truck first was.
    var origin by remember(collecting) { mutableStateOf(if (collecting) null else pickup) }
    if (origin == null && truck != null) origin = Place("", truck)
    val from = origin
    val to = if (collecting) pickup else dropoff
    val road by key(from, to) {
        produceState(emptyList<LatLng>()) {
            if (from != null) {
                val found = router.path(from, to)
                if (found is Outcome.Success) value = found.value.thinned(TRACKED_POINTS)
            }
        }
    }

    var shown by remember { mutableStateOf<Pair<LatLng, Float>?>(null) }
    val progress = remember { Animatable(0f) }
    var way by remember { mutableStateOf(emptyList<LatLng>()) }
    var heard by remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }
    LaunchedEffect(truck) {
        if (truck == null) return@LaunchedEffect
        // Taking about as long as the next report is in coming keeps it moving rather than hopping.
        val since = heard?.elapsedNow()?.inWholeMilliseconds?.toInt()
        heard = TimeSource.Monotonic.markNow()
        val last = shown
        if (last == null) {
            val ahead = road.takeIf { it.size > 1 }?.let { remaining(it, truck) }
            shown = truck to (ahead?.let { along(it, 0f).second } ?: truck.headingTo(to.location))
            return@LaunchedEffect
        }
        way = wayBetween(last.first, truck, road)
        progress.snapTo(0f)
        progress.animateTo(1f, tween((since ?: MIN_GLIDE_MS).coerceIn(MIN_GLIDE_MS, MAX_GLIDE_MS), easing = LinearEasing))
    }
    LaunchedEffect(Unit) {
        snapshotFlow { progress.value }.collect { done ->
            if (way.size > 1 && done > 0f) shown = along(way, done)
        }
    }

    // Framed once for each leg, so the camera holds still while the truck moves.
    val scene = remember(collecting, from, road.isEmpty()) {
        val framed = sceneFor(listOfNotNull(from?.location, to.location), road)
        framed.copy(zoom = framed.zoom - 0.4)
    }
    val here = shown
    val left = if (here == null) road else remaining(road, here.first)
    ControlledMap(
        scene, Modifier.fillMaxWidth().height(360.dp),
        RouteDrawing(
            pickup = pickup.location, dropoff = dropoff.location.takeUnless { collecting }, line = left,
            truck = here?.first, truckHeading = here?.second ?: 0f,
        ),
        fullScreenTitle = stringResource(Res.string.map),
    )
}

private const val TRACKED_POINTS = 800
private const val MIN_GLIDE_MS = 1000
private const val MAX_GLIDE_MS = 8000
