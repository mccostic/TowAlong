package com.towalong.app.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.towalong.app.data.Router
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import org.koin.compose.koinInject

/** The pick-up, the drop-off and the road between them. Nothing until one end is chosen. */
@Composable
fun RoutePreview(from: Place?, to: Place?) {
    if (!isMapAvailable() || (from == null && to == null)) return
    val router: Router = koinInject()
    val road by produceState(emptyList<LatLng>(), from, to) {
        value = emptyList()
        if (from != null && to != null) {
            val found = router.route(from, to)
            if (found is Outcome.Success) value = found.value
        }
    }
    val markers = listOfNotNull(from?.location, to?.location)
    NativeMap(sceneFor(markers, road), {}, Modifier.fillMaxWidth().height(220.dp))
}

/** Full screen: move the map under the pin, then confirm. */
@Composable
internal fun MapChooser(start: LatLng?, onChoose: (LatLng) -> Unit, onDismiss: () -> Unit) {
    val scene = remember { sceneFor(listOfNotNull(start)).copy(markers = emptyList()) }
    var center by remember { mutableStateOf(scene.center) }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(TowAlong.colors.background).safeDrawingPadding().padding(TowAlong.spacing.md),
            verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        ) {
            TowAlongText("Move the map so the dot is on the spot.")
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                NativeMap(scene, { center = it }, Modifier.fillMaxSize())
                Box(Modifier.size(18.dp).background(TowAlong.colors.primary, CircleShape))
            }
            TowAlongButton("Use this spot", { onChoose(center) }, Modifier.fillMaxWidth())
            TowAlongButton("Cancel", onDismiss, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
        }
    }
}
