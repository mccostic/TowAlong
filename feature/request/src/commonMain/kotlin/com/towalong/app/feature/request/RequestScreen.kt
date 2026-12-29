package com.towalong.app.feature.request

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.Choices
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.designsystem.Field
import com.towalong.app.designsystem.Heading
import com.towalong.app.designsystem.Hint
import com.towalong.app.designsystem.PrimaryButton
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.SecondaryButton
import com.towalong.app.designsystem.SectionCard
import com.towalong.app.designsystem.Title
import com.towalong.app.designsystem.Toggle
import com.towalong.app.designsystem.TownPicker
import com.towalong.app.designsystem.label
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

    Screen {
        Title("Request a tow")
        TownPicker("Pick-up", form.pickup) { edit(form.copy(pickup = it)) }
        TownPicker("Drop-off", form.dropoff) { edit(form.copy(dropoff = it)) }
        Heading("Vehicle")
        Choices(VehicleClass.entries, form.vehicleClass, { it.label }) { edit(form.copy(vehicleClass = it)) }
        Field(form.description, { edit(form.copy(description = it)) }, "Make, model and what's wrong")
        Toggle("It rolls and goes into neutral", form.rolls) { edit(form.copy(rolls = it)) }
        Heading("When")
        Choices(listOf(null, 0, 1, 2, 3), form.time.daysAhead, ::dayLabel) {
            edit(form.copy(time = form.time.copy(daysAhead = it)))
        }
        if (form.time.daysAhead != null) {
            Choices(listOf(8, 11, 14, 17, 20), form.time.hour, { "$it:00" }) {
                edit(form.copy(time = form.time.copy(hour = it)))
            }
        }
        Field(form.note, { edit(form.copy(note = it)) }, "Note for the driver (optional)")
        PrimaryButton("Find trucks heading that way", { onIntent(RequestIntent.Search) }, busy = state.busy, enabled = form.isComplete)
        ErrorText(state.error)
        state.matches?.let { matches ->
            if (matches.isEmpty()) Hint("No posted trip fits. Send your request to trucks near the pick-up.")
            matches.forEach { MatchCard(it, state.busy, onIntent) }
            SecondaryButton("Send to any truck nearby", { onIntent(RequestIntent.SendToNearby) }, enabled = !state.busy)
        }
    }
}

@Composable
private fun MatchCard(match: TripMatch, busy: Boolean, onIntent: (RequestIntent) -> Unit) {
    val trip = match.trip
    SectionCard {
        Heading(trip.providerName)
        Text("${trip.origin.name} → ${trip.destination.name}, leaving ${trip.departure.label()}")
        Hint(
            "${trip.truck.type.label} · about ${match.addedMinutes} min added" +
                (trip.priceCad?.let { " · asking $$it" } ?: ""),
        )
        PrimaryButton("Book this truck", { onIntent(RequestIntent.Book(match)) }, enabled = !busy)
    }
}

private fun dayLabel(daysAhead: Int?): String = when (daysAhead) {
    null -> "Now"
    0 -> "Today"
    1 -> "Tomorrow"
    else -> "In $daysAhead days"
}
