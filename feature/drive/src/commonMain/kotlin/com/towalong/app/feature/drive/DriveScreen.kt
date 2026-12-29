package com.towalong.app.feature.drive

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.Choices
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.designsystem.Field
import com.towalong.app.designsystem.Heading
import com.towalong.app.designsystem.Hint
import com.towalong.app.designsystem.JobCard
import com.towalong.app.designsystem.PrimaryButton
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.SecondaryButton
import com.towalong.app.designsystem.SectionCard
import com.towalong.app.designsystem.Title
import com.towalong.app.designsystem.Toggle
import com.towalong.app.designsystem.TownPicker
import com.towalong.app.designsystem.label
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.TruckType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun DriveScreen(onOpenJob: (String) -> Unit, viewModel: DriveViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DriveContent(state, onOpenJob, viewModel::onIntent)
}

@Composable
internal fun DriveContent(state: DriveState, onOpenJob: (String) -> Unit, onIntent: (DriveIntent) -> Unit) {
    Screen {
        Title("Offer towing")
        ErrorText(state.error)
        if (state.loading) return@Screen Hint("Loading…")
        val provider = state.provider ?: return@Screen ApplicationForm(state, onIntent)
        Heading(provider.businessName)
        Hint("${provider.truck.type.label}, up to ${provider.truck.maxWeightKg} kg")
        when (provider.status) {
            ProviderStatus.APPROVED -> Dashboard(state, provider, onOpenJob, onIntent)
            ProviderStatus.REJECTED -> Hint("Your application was not approved. Contact support.")
            else -> {
                Hint("We're reviewing your application. Upload your documents to speed it up.")
                Documents(provider, onIntent)
            }
        }
    }
}

@Composable
private fun ApplicationForm(state: DriveState, onIntent: (DriveIntent) -> Unit) {
    val form = state.application
    fun edit(changed: Application) = onIntent(DriveIntent.EditApplication(changed))

    Hint("Fill empty return trips and take jobs near you. We check every provider before they go live.")
    Field(form.businessName, { edit(form.copy(businessName = it)) }, "Business name")
    Choices(TruckType.entries, form.truckType, { it.label }) { edit(form.copy(truckType = it)) }
    Heading("Heaviest vehicle you can carry")
    Choices(listOf(2000, 3500, 5000, 8000), form.maxWeightKg, { "$it kg" }) { edit(form.copy(maxWeightKg = it)) }
    PrimaryButton("Apply", { onIntent(DriveIntent.Apply) }, busy = state.busy, enabled = form.businessName.isNotBlank())
}

@Composable
private fun Documents(provider: ProviderDetails, onIntent: (DriveIntent) -> Unit) {
    DocumentKind.entries.forEach { kind ->
        val scope = rememberCoroutineScope()
        val picker = rememberFilePickerLauncher { file ->
            if (file != null) scope.launch { onIntent(DriveIntent.Upload(kind, file.name, file.readBytes())) }
        }
        val name = when (kind) {
            DocumentKind.DRIVER_LICENCE -> "driver's licence"
            DocumentKind.VEHICLE_REGISTRATION -> "vehicle registration"
            DocumentKind.INSURANCE -> "insurance"
        }
        SecondaryButton(if (kind in provider.documents) "Replace $name ✓" else "Upload $name", { picker.launch() })
    }
}

@Composable
private fun Dashboard(state: DriveState, provider: ProviderDetails, onOpenJob: (String) -> Unit, onIntent: (DriveIntent) -> Unit) {
    val at = provider.availableAt
    val radius = provider.availableRadiusKm

    Heading("Nearby now")
    Toggle("Take jobs near me", at != null) { on ->
        onIntent(DriveIntent.SetAvailability(if (on) RoadNetwork.town("Moncton") else null, radius))
    }
    if (at != null) {
        TownPicker("I'm in", at) { onIntent(DriveIntent.SetAvailability(it, radius)) }
        Choices(listOf(25, 50, 100), radius, { "$it km" }) { onIntent(DriveIntent.SetAvailability(at, it)) }
        if (state.nearby.isEmpty()) Hint("No open jobs near ${at.name} yet.")
        state.nearby.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
    }
    Hint("Bookings on your trips appear under Jobs.")

    Heading("Your return trips")
    state.trips.forEach { trip ->
        SectionCard {
            Text("${trip.origin.name} → ${trip.destination.name}")
            Hint("${trip.departure.label()} · up to ${trip.maxDetourKm} km off route")
            SecondaryButton("Withdraw", { onIntent(DriveIntent.WithdrawTrip(trip.id)) }, enabled = !state.busy)
        }
    }

    val form = state.tripForm
    fun edit(changed: TripForm) = onIntent(DriveIntent.EditTrip(changed))

    Heading("Post a return trip")
    TownPicker("From", form.origin) { edit(form.copy(origin = it)) }
    TownPicker("To", form.destination) { edit(form.copy(destination = it)) }
    Choices(listOf(0, 1, 2, 3), form.daysAhead, { if (it == 0) "Today" else if (it == 1) "Tomorrow" else "In $it days" }) {
        edit(form.copy(daysAhead = it))
    }
    Choices(listOf(8, 11, 14, 17, 20), form.hour, { "$it:00" }) { edit(form.copy(hour = it)) }
    Hint("Furthest you'll leave your route")
    Choices(listOf(5, 15, 30, 50), form.maxDetourKm, { "$it km" }) { edit(form.copy(maxDetourKm = it)) }
    Field(form.price, { edit(form.copy(price = it.filter(Char::isDigit))) }, "Asking price in CAD (optional)", keyboard = KeyboardType.Number)
    PrimaryButton("Post trip", { onIntent(DriveIntent.PostTrip) }, busy = state.busy, enabled = form.isComplete)

    Heading("Documents")
    Documents(provider, onIntent)
}
