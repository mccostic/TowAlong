package com.towalong.app.maps

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.towalong.app.data.Router
import com.towalong.app.data.Trip
import com.towalong.app.designsystem.clockLabel
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.distanceKmTo
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * The truck on its way, gliding from each place its phone reports to the next, along the road to where it is
 * going: to the pick-up while [collecting], then on to the drop-off.
 */
@Composable
fun LiveTruckMap(pickup: Place, dropoff: Place, collecting: Boolean, moving: Boolean, truck: LatLng?) {
    if (!isMapAvailable()) return
    val router: Router = koinInject()
    val to = if (collecting) pickup else dropoff
    val latest by rememberUpdatedState(truck)
    // The road from where the truck is, asked for again as time passes and the traffic changes, or at once when
    // it goes another way.
    var trip by remember(collecting) { mutableStateOf<Trip?>(null) }
    LaunchedEffect(collecting) {
        while (true) {
            val from = latest
            if (from == null) {
                delay(LOOK_MS)
                continue
            }
            val found = router.trip(Place("", from), to)
            if (found is Outcome.Success) trip = found.value.copy(path = found.value.path.thinned(TRACKED_POINTS))
            var waited = 0L
            val wait = if (found is Outcome.Success) ASK_AGAIN_MS else RETRY_MS
            while (waited < wait) {
                delay(LOOK_MS)
                waited += LOOK_MS
                val now = latest
                if (waited >= RETRY_MS && now != null && trip?.isLeftBy(now) == true) break
            }
        }
    }
    val road = trip?.path.orEmpty()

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

    val here = shown
    val arrived = here != null && here.first.distanceKmTo(to.location) < ARRIVING_KM
    // Framed once for each leg, so the camera holds still while the truck moves, and again, close in, when it
    // gets there.
    val scene = remember(collecting, road.isEmpty(), arrived) {
        if (arrived) {
            sceneFor(listOfNotNull(here?.first, to.location))
        } else {
            sceneFor(listOfNotNull(road.firstOrNull() ?: truck, to.location), road)
        }
    }
    val left = if (here == null) road else remaining(road, here.first)
    ControlledMap(
        scene,
        Modifier.fillMaxWidth().height(360.dp),
        RouteDrawing(
            pickup = pickup.location,
            dropoff = dropoff.location.takeUnless { collecting },
            line = left,
            truck = here?.first,
            truckHeading = here?.second ?: 0f,
        ),
        fullScreenTitle = stringResource(Res.string.map),
        banner = {
            val known = trip
            // Only while it is on the road: not while the vehicle is loading or once it is there.
            if (moving && known != null && here != null) EtaBanner(etaFor(known, here.first), collecting)
        },
    )
}

/** How long the time to arrive is left as it is, and how soon another road may be asked for. */
private const val ASK_AGAIN_MS = 60_000L
private const val RETRY_MS = 15_000L
private const val LOOK_MS = 1_000L

private const val TRACKED_POINTS = 800
private const val MIN_GLIDE_MS = 1000
private const val MAX_GLIDE_MS = 8000

/** "Pick-up in 12 min", and when and how far that is. */
@Composable
private fun EtaBanner(eta: Eta, collecting: Boolean) {
    val minutes = ceil(eta.time / 1.minutes).toInt()
    val arriving = eta.km < ARRIVING_KM
    // The time of arrival moves on even while the truck stands still.
    val now by produceState(Clock.System.now()) {
        while (true) {
            delay(CLOCK_MS)
            value = Clock.System.now()
        }
    }
    val title = when {
        arriving -> stringResource(Res.string.arriving_now)
        collecting -> stringResource(Res.string.pickup_in, minutes.coerceAtLeast(1))
        else -> stringResource(Res.string.dropoff_in, minutes.coerceAtLeast(1))
    }
    Column(
        Modifier.shadow(TowAlong.spacing.xxs, RoundedCornerShape(TowAlong.spacing.md))
            .background(TowAlong.colors.background, RoundedCornerShape(TowAlong.spacing.md))
            .padding(horizontal = TowAlong.spacing.lg, vertical = TowAlong.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TowAlongText(title, role = TextRole.Subtitle)
        if (!arriving) {
            val distance = if (eta.km >= 1) {
                stringResource(Res.string.distance_km, eta.km.roundToInt())
            } else {
                stringResource(Res.string.distance_m, ((eta.km * 20).roundToInt() * 50).coerceAtLeast(50))
            }
            TowAlongText(
                stringResource(Res.string.eta_detail, (now + eta.time).clockLabel(), distance),
                role = TextRole.BodySmall,
                muted = true,
            )
        }
    }
}

private const val ARRIVING_KM = 0.1
private const val CLOCK_MS = 10_000L
