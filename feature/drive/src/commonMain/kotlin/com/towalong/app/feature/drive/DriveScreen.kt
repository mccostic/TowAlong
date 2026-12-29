package com.towalong.app.feature.drive

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongChoiceGroup
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSkeleton
import com.towalong.app.designsystem.components.TowAlongSwitch
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.patterns.TownSelect
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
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
fun DriveScreen(onOpenJob: (String) -> Unit, onBack: (() -> Unit)? = null, viewModel: DriveViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DriveContent(state, onOpenJob, onBack, viewModel::onIntent)
}

@Composable
internal fun DriveContent(state: DriveState, onOpenJob: (String) -> Unit, onBack: (() -> Unit)?, onIntent: (DriveIntent) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar(if (state.provider == null) "Register your company" else "Your truck", onBack = onBack) }) {
        TowAlongScreen {
            AppErrorAlert(state.error)
            if (state.loading) {
                TowAlongSkeleton(height = 160.dp)
                return@TowAlongScreen
            }
            val provider = state.provider
            if (provider == null) {
                ApplicationForm(state, onIntent)
                return@TowAlongScreen
            }
            TowAlongListItem(
                provider.businessName,
                supporting = "${provider.truck.type.label}, up to ${provider.truck.maxWeightKg} kg",
                leading = { TowAlongAvatar(provider.businessName) },
            )
            when (provider.status) {
                ProviderStatus.APPROVED -> Dashboard(state, provider, onOpenJob, onIntent)
                ProviderStatus.REJECTED -> TowAlongAlert("Your application was not approved. Contact support.", tone = Tone.Danger)
                else -> {
                    TowAlongAlert("We're reviewing your application. You'll be able to take jobs once it's approved.", tone = Tone.Warning)
                    if (state.acceptsDocuments) Documents(provider, onIntent)
                }
            }
        }
    }
}

@Composable
private fun ApplicationForm(state: DriveState, onIntent: (DriveIntent) -> Unit) {
    val form = state.application
    fun edit(changed: Application) = onIntent(DriveIntent.EditApplication(changed))

    TowAlongText("Fill your empty drive back and take jobs near you. We check every provider before they go live.", muted = true)
    TowAlongTextField(form.businessName, { edit(form.copy(businessName = it)) }, "Business name")
    TowAlongText("Truck", role = TextRole.Subtitle)
    TowAlongChoiceGroup(TruckType.entries, form.truckType, { it.label }, { edit(form.copy(truckType = it)) })
    TowAlongText("Heaviest vehicle you can carry", role = TextRole.Subtitle)
    TowAlongChoiceGroup(listOf(2000, 3500, 5000, 8000), form.maxWeightKg, { "$it kg" }, { edit(form.copy(maxWeightKg = it)) })
    TowAlongButton(
        "Apply", { onIntent(DriveIntent.Apply) }, Modifier.fillMaxWidth(),
        loading = state.busy, enabled = form.businessName.isNotBlank(),
    )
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
        val uploaded = kind in provider.documents
        TowAlongButton(
            if (uploaded) "Replace $name" else "Upload $name", { picker.launch() }, Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline, icon = if (uploaded) TowAlongIcons.Check else TowAlongIcons.Upload,
        )
    }
}

@Composable
private fun Dashboard(state: DriveState, provider: ProviderDetails, onOpenJob: (String) -> Unit, onIntent: (DriveIntent) -> Unit) {
    val at = provider.availableAt
    val radius = provider.availableRadiusKm

    TowAlongText("Nearby now", role = TextRole.Subtitle)
    TowAlongSwitch("Take jobs near me", at != null, { on ->
        onIntent(DriveIntent.SetAvailability(if (on) RoadNetwork.town("Moncton") else null, radius))
    })
    if (at != null) {
        TownSelect("I'm in", at) { onIntent(DriveIntent.SetAvailability(it, radius)) }
        TowAlongChoiceGroup(listOf(25, 50, 100), radius, { "$it km" }, { onIntent(DriveIntent.SetAvailability(at, it)) })
        if (state.nearby.isEmpty()) TowAlongText("No open jobs near ${at.name} yet.", muted = true)
        state.nearby.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
    }
    TowAlongText("Bookings while you're listed appear under Jobs.", role = TextRole.BodySmall, muted = true)
    TowAlongDivider()

    TowAlongText("Heading somewhere?", role = TextRole.Subtitle)
    val listed = state.trips.firstOrNull()
    if (listed != null) {
        TowAlongCard(variant = CardVariant.Highlighted) {
            TowAlongText("You're listed: ${listed.origin.name} → ${listed.destination.name}", role = TextRole.Subtitle)
            TowAlongText("Customers along the way can book you.", role = TextRole.BodySmall)
            TowAlongButton(
                "Stop listing", { onIntent(DriveIntent.WithdrawTrip(listed.id)) },
                variant = ButtonVariant.Outline, size = ButtonSize.Small, enabled = !state.busy,
            )
        }
    } else {
        val form = state.tripForm
        // Start from the town the provider is already working from.
        val from = form.origin ?: at
        fun edit(changed: TripForm) = onIntent(DriveIntent.EditTrip(changed.copy(origin = changed.origin ?: from)))

        TowAlongText("Set your destination as you're about to leave, and customers will see you.", muted = true)
        TownSelect("Leaving from", from) { edit(form.copy(origin = it)) }
        TownSelect("Heading to", form.destination) { edit(form.copy(destination = it)) }
        TowAlongTextField(
            form.price, { edit(form.copy(price = it.filter(Char::isDigit))) }, "Asking price in CAD (optional)",
            keyboardType = KeyboardType.Number,
        )
        TowAlongButton(
            "List me", {
                edit(form)
                onIntent(DriveIntent.PostTrip)
            },
            Modifier.fillMaxWidth(),
            loading = state.busy, enabled = from != null && form.destination != null && from != form.destination,
        )
    }

    if (state.acceptsDocuments) {
        TowAlongDivider()
        TowAlongText("Documents", role = TextRole.Subtitle)
        Documents(provider, onIntent)
    }
}
