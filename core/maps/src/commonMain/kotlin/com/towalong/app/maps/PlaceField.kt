package com.towalong.app.maps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongActionRow
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongPickerBox
import com.towalong.app.designsystem.components.TowAlongRouteFields
import com.towalong.app.designsystem.components.TowAlongSearchBar
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.Place
import com.towalong.app.mvi.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

/** One place, chosen on its own search screen. */
@Composable
fun PlaceField(label: String, placeholder: String, selected: Place?, onSelect: (Place) -> Unit) {
    var searching by remember { mutableStateOf(false) }
    TowAlongText(label, role = TextRole.Label)
    TowAlongPickerBox(label, selected?.name, placeholder, { searching = true })
    if (searching) {
        PlaceSearchScreen(label, placeholder, selected, offerMyLocation = true, onSelect, onDismiss = { searching = false })
    }
}

/** A journey: where from and where to. */
@Composable
fun PlaceRouteFields(
    fromLabel: String,
    fromPlaceholder: String,
    from: Place?,
    toLabel: String,
    toPlaceholder: String,
    to: Place?,
    onChange: (from: Place?, to: Place?) -> Unit,
) {
    var editing by remember { mutableStateOf<String?>(null) }
    TowAlongRouteFields(
        fromLabel, from?.name, fromPlaceholder, { editing = fromLabel },
        toLabel, to?.name, toPlaceholder, { editing = toLabel },
        onSwap = { onChange(to, from) },
    )
    when (editing) {
        fromLabel -> PlaceSearchScreen(
            fromLabel, fromPlaceholder, from, offerMyLocation = true, { onChange(it, to) }, onDismiss = { editing = null },
        )
        // Where the vehicle is going is rarely where the person is standing.
        toLabel -> PlaceSearchScreen(
            toLabel, toPlaceholder, to, offerMyLocation = false, { onChange(from, it) }, onDismiss = { editing = null },
        )
    }
}

@Composable
private fun PlaceSearchScreen(
    label: String,
    placeholder: String,
    selected: Place?,
    offerMyLocation: Boolean,
    onSelect: (Place) -> Unit,
    onDismiss: () -> Unit,
) {
    val model: PlaceViewModel = koinViewModel(key = label)
    val state by model.state.collectAsStateWithLifecycle()
    var onMap by remember { mutableStateOf(false) }
    val mapAvailable = isMapAvailable()

    fun close() {
        model.onIntent(PlaceIntent.Closed)
        onDismiss()
    }
    CollectEffects(model.effects) { effect ->
        when (effect) {
            is PlaceEffect.Chosen -> {
                onSelect(effect.place)
                close()
            }
        }
    }
    LaunchedEffect(Unit) { model.onIntent(PlaceIntent.Opened) }
    val locate = rememberWithLocation { model.onIntent(PlaceIntent.UseCurrentLocation) }

    TowAlongFullScreen(label, ::close) {
        TowAlongSearchBar(
            state.query, { model.onIntent(PlaceIntent.Typed(it)) }, placeholder, ::close,
            Modifier.padding(horizontal = TowAlong.spacing.md, vertical = TowAlong.spacing.sm),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            if (offerMyLocation) {
                TowAlongActionRow(TowAlongIcons.Navigation, if (state.locating) "Finding you…" else "Your location", locate)
                TowAlongDivider()
            }
            if (mapAvailable) {
                TowAlongActionRow(TowAlongIcons.Pin, "Choose on map", { onMap = true })
                TowAlongDivider()
            }
            Column(Modifier.padding(horizontal = TowAlong.spacing.lg), Arrangement.spacedBy(TowAlong.spacing.xs)) {
                if (!mapAvailable) {
                    TowAlongText(
                        "This build has no Mapbox token, so only New Brunswick towns can be searched.",
                        role = TextRole.BodySmall, muted = true,
                    )
                }
                AppErrorAlert(state.error)
                // Earlier suggestions stay while more is typed; placeholders are only for having none to show.
                if (state.searching && state.suggestions.isEmpty()) {
                    TowAlongLoading { repeat(6) { TowAlongSkeletonListItem(it, supporting = true) } }
                }
                state.suggestions.forEach { suggestion ->
                    TowAlongListItem(
                        suggestion.name,
                        supporting = suggestion.detail.ifEmpty { null },
                        onClick = { model.onIntent(PlaceIntent.Pick(suggestion)) },
                    )
                    TowAlongDivider()
                }
            }
        }
    }
    if (onMap) {
        MapChooser(
            start = selected?.location ?: state.near,
            pin = state.pin,
            searching = state.pinSearching,
            onMove = { model.onIntent(PlaceIntent.MapMoved(it)) },
            onChoose = {
                onMap = false
                model.onIntent(PlaceIntent.PickedOnMap(it))
            },
            onDismiss = { onMap = false },
        )
    }
}
