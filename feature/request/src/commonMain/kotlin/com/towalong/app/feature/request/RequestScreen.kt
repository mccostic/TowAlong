package com.towalong.app.feature.request

import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDateTimeField
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongSelect
import com.towalong.app.designsystem.components.TowAlongSwitch
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.rememberNow
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.maps.PlaceRouteFields
import com.towalong.app.maps.RoutePreview
import com.towalong.app.model.TripMatch
import com.towalong.app.model.VehicleClass
import com.towalong.app.mvi.CollectEffects
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RequestScreen(onOpenJob: (String) -> Unit, viewModel: RequestViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is RequestEffect.OpenJob -> onOpenJob(effect.jobId)
        }
    }
    RequestContent(state, viewModel::onIntent)
}

@Composable
internal fun RequestContent(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun edit(changed: RequestForm) = onIntent(RequestIntent.Edit(changed))
    // Time goes on while the form is being filled in, and what was chosen can fall behind it.
    val now by rememberNow()
    val passed = form.scheduledFor?.let { it <= now } == true

    TowAlongScaffold(topBar = { TowAlongTopBar("Request a tow") }) {
        TowAlongScreen(
            actions = {
                AppErrorAlert(state.error)
                TowAlongButton(
                    "Find trucks heading that way", { onIntent(RequestIntent.Search) }, Modifier.fillMaxWidth(),
                    size = ButtonSize.Large, loading = state.busy && !state.searching,
                    enabled = form.isComplete && !passed && !state.busy,
                )
            },
        ) {
            val headingOut = state.headingOut
            if (headingOut == null) {
                TowAlongLoading {
                    TowAlongSkeletonText(0.55f, TextRole.Subtitle)
                    TowAlongSkeletonListItem(leading = true, supporting = true)
                }
                TowAlongDivider()
            } else if (headingOut.isNotEmpty() && state.matches == null) {
                TowAlongText("Trucks heading out now", role = TextRole.Subtitle)
                headingOut.forEach { trip ->
                    TowAlongListItem(
                        trip.providerName,
                        supporting = "${trip.origin.name} → ${trip.destination.name} · ${trip.truck.type.label}",
                        leading = { TowAlongAvatar(trip.providerName) },
                    )
                }
                TowAlongDivider()
            }
            PlaceRouteFields(
                "Pick-up", "Choose pick-up", form.pickup, "Drop-off", "Choose destination", form.dropoff,
            ) { pickup, dropoff -> edit(form.copy(pickup = pickup, dropoff = dropoff)) }
            RoutePreview(form.pickup, form.dropoff)
            TowAlongText("Vehicle", role = TextRole.Subtitle)
            TowAlongScrollingChoices(VehicleClass.entries, form.vehicleClass, { it.label }, { edit(form.copy(vehicleClass = it)) })
            TowAlongSelect(
                "Make", state.makes.items, form.make.ifEmpty { null }, { it }, { edit(form.copy(make = it)) },
                custom = { it }, fullScreen = true, loading = state.makes.loading, message = state.makes.failure(),
                onOpen = { onIntent(RequestIntent.LoadMakes) },
            )
            TowAlongSelect(
                "Model", state.models.items, form.model.ifEmpty { null }, { it }, { edit(form.copy(model = it)) },
                placeholder = if (form.make.isEmpty()) "Choose the make first" else "Choose",
                enabled = form.make.isNotEmpty(),
                custom = { it }, fullScreen = true, loading = state.models.loading, message = state.models.failure(),
                onOpen = { onIntent(RequestIntent.LoadModels) },
            )
            TowAlongTextField(
                form.problem, { edit(form.copy(problem = it)) }, "What's wrong",
                placeholder = "Flat battery, won't start…", singleLine = false, minLines = 2,
            )
            TowAlongSwitch("It rolls and goes into neutral", form.rolls, { edit(form.copy(rolls = it)) })
            TowAlongDateTimeField(
                "When", form.scheduledFor, { edit(form.copy(scheduledFor = it)) }, now, emptyText = "As soon as possible",
            )
            TowAlongTextField(form.note, { edit(form.copy(note = it)) }, "Note for the driver (optional)", singleLine = false, minLines = 2)
            if (state.searching) TowAlongLoading { repeat(2) { MatchCardSkeleton() } }
            state.matches?.let { matches ->
                if (matches.isEmpty()) TowAlongAlert("No truck heading that way right now. Send your request to trucks near the pick-up.")
                matches.forEach { MatchCard(it, state.busy, onIntent) }
                TowAlongButton(
                    "Send to any truck nearby", { onIntent(RequestIntent.SendToNearby) }, Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Outline, enabled = !state.busy,
                )
            }
        }
    }
}

/** [MatchCard] while trucks are being looked for. */
@Composable
private fun MatchCardSkeleton() {
    TowAlongCard {
        TowAlongSkeletonListItem(leading = true, supporting = true)
        TowAlongSkeletonText(0.7f)
        TowAlongSkeletonButton()
    }
}

@Composable
private fun MatchCard(match: TripMatch, busy: Boolean, onIntent: (RequestIntent) -> Unit) {
    val trip = match.trip
    TowAlongCard {
        TowAlongListItem(
            trip.providerName,
            supporting = "${trip.truck.type.label} · about ${match.addedMinutes} min added",
            leading = { TowAlongAvatar(trip.providerName) },
            trailing = { trip.priceCad?.let { TowAlongBadge("Asking $$it", tone = Tone.Success) } },
        )
        TowAlongText("${trip.origin.name} → ${trip.destination.name}, heading out now")
        TowAlongButton("Book this truck", { onIntent(RequestIntent.Book(match)) }, Modifier.fillMaxWidth(), enabled = !busy)
    }
}

private fun Choices.failure() = if (failed) "Couldn't load the list. Type it in the search box instead." else null
