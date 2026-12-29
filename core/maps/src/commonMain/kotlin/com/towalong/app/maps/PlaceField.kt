package com.towalong.app.maps

import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongFieldAction
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.Place
import com.towalong.app.mvi.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

/** Type an address, or use where you are. Once chosen, tap it to change it. */
@Composable
fun PlaceField(label: String, selected: Place?, onSelect: (Place?) -> Unit) {
    val model: PlaceViewModel = koinViewModel(key = label)
    val state by model.state.collectAsStateWithLifecycle()
    CollectEffects(model.effects) { effect ->
        when (effect) {
            is PlaceEffect.Chosen -> onSelect(effect.place)
        }
    }
    val locate = rememberWithLocation { model.onIntent(PlaceIntent.UseCurrentLocation) }

    if (selected != null) {
        TowAlongText(label, role = TextRole.Label)
        TowAlongListItem(selected.name, supporting = "Tap to change", onClick = { onSelect(null) })
        return
    }
    TowAlongTextField(
        state.query, { model.onIntent(PlaceIntent.Typed(it)) }, label,
        placeholder = "Address or place",
        trailing = {
            TowAlongFieldAction(TowAlongIcons.MyLocation, "Use my current location", locate, loading = state.locating)
        },
    )
    // Earlier suggestions stay while more is typed; placeholders are only for having none to show.
    if (state.searching && state.suggestions.isEmpty()) {
        TowAlongLoading { repeat(3) { TowAlongSkeletonListItem(it, supporting = true) } }
    }
    state.suggestions.forEach { suggestion ->
        TowAlongListItem(
            suggestion.name,
            supporting = suggestion.detail.ifEmpty { null },
            onClick = { model.onIntent(PlaceIntent.Pick(suggestion)) },
        )
    }
    if (isMapAvailable()) {
        var choosing by remember { mutableStateOf(false) }
        TowAlongButton("Choose on map", { choosing = true }, variant = ButtonVariant.Ghost)
        if (choosing) {
            MapChooser(
                start = null,
                onChoose = {
                    choosing = false
                    model.onIntent(PlaceIntent.PickedOnMap(it))
                },
                onDismiss = { choosing = false },
            )
        }
    }
    AppErrorAlert(state.error)
}
