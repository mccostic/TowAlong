package com.towalong.app.maps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.RouteStop
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongActionRow
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongFullScreen
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongPlaceRow
import com.towalong.app.designsystem.components.TowAlongRouteCard
import com.towalong.app.designsystem.components.TowAlongSheetHeader
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.patterns.message
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.Place
import com.towalong.app.mvi.CollectEffects
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** One end of what the search screen is filling in. */
private data class End(val label: String, val placeholder: String, val place: Place?)

/** One place, chosen on the search screen. [trailing] sits at the end of the field, for something about the place. */
@Composable
fun PlaceField(
    label: String,
    placeholder: String,
    selected: Place?,
    trailing: (@Composable () -> Unit)? = null,
    /** Over a map: no label shown, which is then only for screen readers and the search screen, and no outline. */
    floating: Boolean = false,
    onSelect: (Place?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    if (!floating) TowAlongText(label, role = TextRole.Label)
    TowAlongRouteCard(
        listOf(RouteStop(label, selected?.name, placeholder, onClick = { open = true }, trailing = trailing)),
        floating = floating,
    )
    if (open) {
        SearchScreen(stringResource(Res.string.location), listOf(End(label, placeholder, selected)), 0, { onSelect(it.single()) }) {
            open =
                false
        }
    }
}

/** A journey: where from and where to, both filled in on one search screen. */
@Composable
fun PlaceRouteFields(
    fromLabel: String,
    fromPlaceholder: String,
    from: Place?,
    toLabel: String,
    toPlaceholder: String,
    to: Place?,
    /** Only an address with a whole postal code may be chosen for either end. */
    needsPostcode: Boolean = false,
    onChange: (from: Place?, to: Place?) -> Unit,
) {
    var editing by remember { mutableStateOf<Int?>(null) }
    TowAlongRouteCard(
        listOf(
            RouteStop(fromLabel, from?.name, fromPlaceholder, onClick = { editing = 0 }),
            RouteStop(toLabel, to?.name, toPlaceholder, onClick = { editing = 1 }),
        ),
    )
    editing?.let { first ->
        SearchScreen(
            stringResource(Res.string.route),
            listOf(End(fromLabel, fromPlaceholder, from), End(toLabel, toPlaceholder, to)),
            first,
            { onChange(it[0], it[1]) },
            needsPostcode,
        ) { editing = null }
    }
}

@Composable
private fun SearchScreen(
    title: String,
    ends: List<End>,
    first: Int,
    onChange: (List<Place?>) -> Unit,
    needsPostcode: Boolean = false,
    onDismiss: () -> Unit,
) {
    val model: PlaceViewModel = koinViewModel(key = ends.joinToString { it.label })
    val state by model.state.collectAsStateWithLifecycle()
    var active by remember { mutableStateOf(first) }
    var onMap by remember { mutableStateOf(false) }
    val mapAvailable = isMapAvailable()

    fun close() {
        model.onIntent(PlaceIntent.Reset)
        onDismiss()
    }
    fun moveTo(index: Int) {
        if (index == active) return
        model.onIntent(PlaceIntent.Reset)
        active = index
    }
    fun set(index: Int, place: Place?) = onChange(ends.mapIndexed { i, end -> if (i == index) place else end.place })

    CollectEffects(model.effects) { effect ->
        when (effect) {
            is PlaceEffect.Chosen -> {
                set(active, effect.place)
                // On to whatever is still empty, or back to the form.
                val empty = ends.indices.firstOrNull { it != active && ends[it].place == null }
                if (empty == null) close() else moveTo(empty)
            }
        }
    }
    LaunchedEffect(Unit) { model.onIntent(PlaceIntent.Opened(needsPostcode)) }
    val locate = rememberWithLocation { model.onIntent(PlaceIntent.UseCurrentLocation) }

    TowAlongFullScreen(title, ::close) {
        TowAlongSheetHeader(title, ::close)
        TowAlongRouteCard(
            ends.mapIndexed { index, end ->
                val editing = index == active
                RouteStop(
                    label = end.label,
                    // While it is being changed the old choice stays, greyed, until something is typed.
                    value = if (editing) state.query else end.place?.name,
                    placeholder = end.place?.name?.takeIf { editing } ?: end.placeholder,
                    onClick = { moveTo(index) },
                    onType = { if (index == active) model.onIntent(PlaceIntent.Typed(it)) },
                    active = editing,
                    onClear = if (editing && (state.query.isNotEmpty() || end.place != null)) {
                        {
                            if (state.query.isEmpty()) set(index, null) else model.onIntent(PlaceIntent.Typed(""))
                        }
                    } else {
                        null
                    },
                    onMap = if (editing && mapAvailable) ({ onMap = true }) else null,
                )
            },
            Modifier.padding(horizontal = TowAlong.spacing.md, vertical = TowAlong.spacing.sm),
            highlighted = true,
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = TowAlong.spacing.lg)) {
            TowAlongActionRow(
                TowAlongIcons.Navigation,
                if (state.locating) stringResource(Res.string.finding_you) else stringResource(Res.string.current_location),
                locate,
            )
            TowAlongDivider()
            Column(verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
                if (!mapAvailable) {
                    TowAlongText(
                        stringResource(Res.string.no_map_key),
                        role = TextRole.BodySmall,
                        muted = true,
                    )
                }
                state.error?.let { TowAlongAlert(it.message(), tone = Tone.Danger) }
                if (state.noPostcode) TowAlongAlert(stringResource(Res.string.needs_postcode), tone = Tone.Danger)
                // Earlier suggestions stay while more is typed; placeholders are only for having none to show.
                if (state.searching && state.suggestions.isEmpty()) {
                    TowAlongLoading { repeat(6) { TowAlongSkeletonListItem(it, leading = true, supporting = true) } }
                }
            }
            state.suggestions.forEach { suggestion ->
                TowAlongPlaceRow(
                    suggestion.name,
                    suggestion.detail,
                    { model.onIntent(PlaceIntent.Pick(suggestion)) },
                    match = state.query,
                    distance = suggestion.distanceKm?.let { kilometres(it) },
                )
                TowAlongDivider()
            }
        }
    }
    if (onMap) {
        key(active) {
            MapChooser(
                start = ends[active].place?.location ?: state.near,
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
}

/** One decimal, such as "4.3 km". */
@Composable
internal fun kilometres(value: Double): String = (value * 10).roundToInt().let { stringResource(Res.string.km_decimal, it / 10, it % 10) }
