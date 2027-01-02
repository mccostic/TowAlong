package com.towalong.app.maps

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.towalong.app.data.Router
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** The truck and the [stops] it has ahead, numbered in order, with the road through them. [onStop] is told the one pressed. */
@Composable
fun StopsMap(stops: List<LatLng>, truck: LatLng?, onStop: (Int?) -> Unit) {
    if (!isMapAvailable() || stops.isEmpty()) return
    val router: Router = koinInject()
    // Asked for again only when the stops change, or the truck is first found; as it drives, what is behind it
    // is cut off.
    val road by produceState(emptyList<LatLng>(), stops, truck != null) {
        val ways = listOfNotNull(truck) + stops
        value = ways.zipWithNext().flatMap { (from, to) ->
            val found = router.path(Place("", from), Place("", to))
            if (found is Outcome.Success) found.value else listOf(from, to)
        }.thinned(DRAWN_POINTS)
    }
    // The camera holds still while the truck moves.
    val scene = remember(stops, road.isEmpty()) { sceneFor(listOfNotNull(truck) + stops, road) }
    ControlledMap(
        scene,
        Modifier.fillMaxWidth().height(360.dp),
        RouteDrawing(
            line = truck?.let { remaining(road, it) } ?: road,
            stops = stops,
            truck = truck,
            truckHeading = truck?.headingTo(stops.first()) ?: 0f,
        ),
        // A press on the map rather than on a pin reports nothing, which puts the picked stop away.
        onPin = { id -> onStop(id.toIntOrNull()) },
        fullScreenTitle = stringResource(Res.string.map),
    )
}

private const val DRAWN_POINTS = 800
