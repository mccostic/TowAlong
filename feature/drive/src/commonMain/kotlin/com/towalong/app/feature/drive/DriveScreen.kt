package com.towalong.app.feature.drive

import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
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
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorAlert
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.maps.PlaceField
import com.towalong.app.maps.PlaceRouteFields
import com.towalong.app.maps.RoutePreview
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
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
                DriveSkeleton()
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

/** The company's header, then the first section of the dashboard. */
@Composable
private fun DriveSkeleton() {
    TowAlongLoading {
        TowAlongSkeletonListItem(leading = true, supporting = true)
        TowAlongSkeletonText(0.35f, TextRole.Subtitle)
        TowAlongSkeletonText(0.85f)
        TowAlongSkeletonField()
        TowAlongSkeletonText(0.45f, TextRole.Subtitle)
        TowAlongSkeletonField()
        TowAlongSkeletonField()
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
    TowAlongText("Say where you are to be offered jobs around there.", muted = true)
    PlaceField("Take jobs near", "Choose where you are", at) { onIntent(DriveIntent.SetAvailability(it, radius)) }
    if (at != null) {
        TowAlongChoiceGroup(listOf(25, 50, 100), radius, { "$it km" }, { onIntent(DriveIntent.SetAvailability(at, it)) })
        val nearby = state.nearby
        if (nearby == null) {
            TowAlongLoading { repeat(2) { JobCardSkeleton() } }
        } else {
            if (nearby.isEmpty()) TowAlongText("No open jobs near ${at.name} yet.", muted = true)
            nearby.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
        }
    }
    TowAlongText("Bookings while you're listed appear under Jobs.", role = TextRole.BodySmall, muted = true)
    TowAlongDivider()

    TowAlongText("Heading somewhere?", role = TextRole.Subtitle)
    val trips = state.trips
    val listed = trips?.firstOrNull()
    if (trips == null) {
        TowAlongLoading {
            TowAlongSkeletonField()
            TowAlongSkeletonField()
            TowAlongSkeletonButton()
        }
    } else if (listed != null) {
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
        fun edit(changed: TripForm) = onIntent(DriveIntent.EditTrip(changed))

        TowAlongText("Set your destination as you're about to leave, and customers will see you.", muted = true)
        PlaceRouteFields(
            "Leaving from", "Choose starting point", form.origin, "Heading to", "Choose destination", form.destination,
        ) { origin, destination -> edit(form.copy(origin = origin, destination = destination)) }
        RoutePreview(form.origin, form.destination)
        TowAlongTextField(
            form.price, { edit(form.copy(price = it)) }, "Asking price in CAD (optional)",
            keyboardType = KeyboardType.Number, digitsOnly = true,
        )
        TowAlongButton(
            "List me", { onIntent(DriveIntent.PostTrip) }, Modifier.fillMaxWidth(),
            loading = state.busy, enabled = form.isComplete,
        )
    }

    if (state.acceptsDocuments) {
        TowAlongDivider()
        TowAlongText("Documents", role = TextRole.Subtitle)
        Documents(provider, onIntent)
    }
}
