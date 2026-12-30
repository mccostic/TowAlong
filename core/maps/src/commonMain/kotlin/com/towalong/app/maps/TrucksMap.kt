package com.towalong.app.maps

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** False where [TrucksMap] shows its fallback instead. */
@Composable
fun isTrucksMapShown(): Boolean = isMapAvailable()

/** A listed truck to be picked from the map. */
data class TruckMark(val id: String, val at: LatLng, val towards: LatLng, val label: String)

/**
 * The trucks that can take a tow, where each is leaving from, with the pick-up and drop-off. [onSelect] is told
 * the one pressed, or null when the map itself is. [fallback] stands in where there is no map.
 */
@Composable
fun TrucksMap(
    pickup: Place,
    dropoff: Place,
    trucks: List<TruckMark>,
    selected: String?,
    onSelect: (String?) -> Unit,
    fallback: @Composable () -> Unit,
) {
    if (!isMapAvailable()) return fallback()
    // Framed around the pick-up and the trucks: it is who is near that matters. A truck that leaves or joins
    // moves nothing unless it changes where they are spread.
    val places = remember(pickup, trucks.map { it.at }) { listOf(pickup.location) + trucks.map { it.at } }
    val scene = remember(places) { sceneFor(places).let { it.copy(markers = emptyList(), zoom = it.zoom - 0.5) } }
    val pins = spread(trucks).map { truck ->
        MapPin(truck.id, truck.at, truck.label, truck.at.headingTo(truck.towards), truck.id == selected, tow = true)
    }
    ControlledMap(
        scene, Modifier.fillMaxWidth().height(320.dp),
        RouteDrawing(pickup = pickup.location, dropoff = dropoff.location, browsing = true, pins = pins),
        onPin = { id -> onSelect(id.ifEmpty { null }) },
        fullScreenTitle = stringResource(Res.string.map),
    )
}

/** Trucks leaving from the very same spot set side by side, or only the top one could be pressed. */
internal fun spread(trucks: List<TruckMark>): List<TruckMark> {
    val taken = mutableMapOf<LatLng, Int>()
    return trucks.map { truck ->
        val before = taken[truck.at] ?: 0
        taken[truck.at] = before + 1
        if (before == 0) truck else truck.copy(at = LatLng(truck.at.lat, truck.at.lng + before * SIDE_BY_SIDE))
    }
}

/** About 300 metres of longitude here. */
private const val SIDE_BY_SIDE = 0.004
