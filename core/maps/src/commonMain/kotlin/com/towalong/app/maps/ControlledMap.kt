package com.towalong.app.maps

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongIconButton
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.holdsScroll
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.LatLng
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * The map with its buttons: closer, further, back to the whole picture, following the truck where there is one,
 * and filling the screen where [fullScreenTitle] names it. Pinching and dragging work as ever.
 */
@Composable
internal fun ControlledMap(
    scene: MapScene,
    modifier: Modifier,
    route: RouteDrawing = RouteDrawing(),
    onCenter: (LatLng) -> Unit = {},
    onReady: () -> Unit = {},
    onPin: (String) -> Unit = {},
    fullScreenTitle: String? = null,
    canReframe: Boolean = true,
    /** Sits over the top of the map, full screen too. */
    banner: @Composable () -> Unit = {},
    more: @Composable ColumnScope.() -> Unit = {},
) {
    var zoomSteps by remember { mutableStateOf(0) }
    var reframes by remember { mutableStateOf(0) }
    var following by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    // A new picture to show, a new leg or an arrival, ends following.
    LaunchedEffect(scene.fit) { following = false }
    Box(modifier) {
        NativeMap(
            scene.copy(request = scene.request + reframes),
            onCenter,
            Modifier.fillMaxSize().holdsScroll(),
            route,
            onReady,
            onPin,
            CameraControl(zoomSteps, route.truck.takeIf { following }),
            // Dragging the map away is asking to look elsewhere.
            onDrag = { following = false },
        )
        Box(Modifier.align(Alignment.TopCenter).padding(TowAlong.spacing.sm)) { banner() }
        Column(
            Modifier.align(Alignment.BottomEnd).padding(TowAlong.spacing.sm),
            Arrangement.spacedBy(TowAlong.spacing.xs),
        ) {
            if (fullScreenTitle != null) {
                MapButton(TowAlongIcons.FullScreen, stringResource(Res.string.full_screen_map)) { expanded = true }
            }
            MapButton(TowAlongIcons.Add, stringResource(Res.string.zoom_in)) { zoomSteps++ }
            MapButton(TowAlongIcons.Remove, stringResource(Res.string.zoom_out)) { zoomSteps-- }
            if (canReframe) {
                MapButton(TowAlongIcons.FitAll, stringResource(Res.string.show_whole_map)) {
                    following = false
                    reframes++
                }
            }
            if (route.truck != null) {
                MapButton(TowAlongIcons.Truck, stringResource(Res.string.follow_truck), on = following) { following = !following }
            }
            more()
        }
    }
    if (expanded && fullScreenTitle != null) {
        TowAlongFullScreen(fullScreenTitle, { expanded = false }) {
            Row(Modifier.padding(horizontal = TowAlong.spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                TowAlongIconButton(TowAlongIcons.Back, stringResource(Res.string.back), { expanded = false })
                TowAlongText(fullScreenTitle, role = TextRole.Title)
            }
            ControlledMap(
                scene,
                Modifier.weight(1f).fillMaxWidth(),
                route,
                // Whatever a press picks is shown under the small map, so go back to it.
                onPin = {
                    onPin(it)
                    if (it.isNotEmpty()) expanded = false
                },
                banner = banner,
            )
        }
    }
}

/** A round button that stands out from the map under it; filled while what it does is [on]. */
@Composable
internal fun MapButton(icon: ImageVector, label: String, on: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.shadow(TowAlong.spacing.xxs, CircleShape).clip(CircleShape)
            .background(if (on) TowAlong.colors.route else TowAlong.colors.background),
    ) {
        TowAlongIconButton(icon, label, onClick)
    }
}
