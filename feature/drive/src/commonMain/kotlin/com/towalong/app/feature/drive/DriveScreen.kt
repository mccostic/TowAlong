package com.towalong.app.feature.drive

import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongActionRow
import com.towalong.app.designsystem.components.TowAlongBottomSheet
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongAlert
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
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.maps.PlaceField
import com.towalong.app.maps.PlaceRouteFields
import com.towalong.app.maps.RoutePreview
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.TruckType
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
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
    val provider = state.provider
    val applying = provider == null || provider.mustApply
    TowAlongScaffold(topBar = { TowAlongTopBar(if (applying) "Register your company" else "Your truck", onBack = onBack) }) {
        // Which form is showing, if any, decides the button at the bottom.
        val actions: (@Composable ColumnScope.() -> Unit)? = when {
            state.loading -> null
            applying -> { { SubmitApplication(state, onIntent) } }
            provider.status == ProviderStatus.APPROVED && state.trips?.isEmpty() == true -> { { ListTrip(state, onIntent) } }
            else -> null
        }
        TowAlongScreen(actions = actions) {
            // Beside the button when there is one, otherwise at the top.
            if (actions == null) AppErrorBanner(state.error)
            if (state.loading) {
                DriveSkeleton()
                return@TowAlongScreen
            }
            if (provider == null || provider.mustApply) {
                if (provider?.status == ProviderStatus.REJECTED) {
                    TowAlongAlert("Your application was not approved. Check your documents and send it again.", tone = Tone.Danger)
                }
                ApplicationForm(state, onIntent)
                return@TowAlongScreen
            }
            if (provider.status == ProviderStatus.APPROVED) {
                Dashboard(state, provider, onOpenJob, onIntent)
            } else {
                TowAlongAlert(
                    "We're reviewing your application and documents. You'll be able to take jobs once it's approved.",
                    tone = Tone.Warning,
                )
            }
        }
    }
}

@Composable
private fun SubmitApplication(state: DriveState, onIntent: (DriveIntent) -> Unit) {
    AppErrorBanner(state.error)
    TowAlongButton(
        "Submit for approval", { onIntent(DriveIntent.Apply) }, Modifier.fillMaxWidth(),
        size = ButtonSize.Large, loading = state.busy, enabled = state.application.isComplete,
    )
}

@Composable
private fun ListTrip(state: DriveState, onIntent: (DriveIntent) -> Unit) {
    AppErrorBanner(state.error)
    TowAlongButton(
        "List me", { onIntent(DriveIntent.PostTrip) }, Modifier.fillMaxWidth(),
        size = ButtonSize.Large, loading = state.busy, enabled = state.tripForm.isComplete,
    )
}

/** The first section of the dashboard. */
@Composable
private fun DriveSkeleton() {
    TowAlongLoading {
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
    val registered = state.provider?.businessName
    if (registered == null) {
        TowAlongTextField(
            form.businessName, { edit(form.copy(businessName = it)) }, "Business name",
            helper = "Check the spelling. It can't be changed later.",
        )
    } else {
        TowAlongListItem(registered, supporting = "Business name. It can't be changed.")
    }
    TowAlongText("Truck", role = TextRole.Subtitle)
    TowAlongChoiceGroup(TruckType.entries, form.truckType, { it.label }, { edit(form.copy(truckType = it)) })
    TowAlongText("Heaviest vehicle you can carry", role = TextRole.Subtitle)
    TowAlongChoiceGroup(listOf(2000, 3500, 5000, 8000), form.maxWeightKg, { "$it kg" }, { edit(form.copy(maxWeightKg = it)) })
    TowAlongText("Documents", role = TextRole.Subtitle)
    TowAlongText("All three are needed. A clear photo or a PDF, up to 5 MB each.", muted = true)
    DocumentKind.entries.forEach { kind ->
        DocumentRow(kind, form.documents[kind]) { onIntent(DriveIntent.Attach(kind, it)) }
    }
}

/** One required document. Photos are in the photo library and PDFs in files, so it asks which to open. */
@Composable
private fun DocumentRow(kind: DocumentKind, chosen: DocumentFile?, onChoose: (DocumentFile) -> Unit) {
    val scope = rememberCoroutineScope()
    var asking by remember { mutableStateOf(false) }
    val picked: (PlatformFile?) -> Unit = { file ->
        if (file != null) scope.launch { onChoose(DocumentFile(file.name, file.readBytes())) }
    }
    val photos = rememberFilePickerLauncher(FileKitType.Image, onResult = picked)
    val files = rememberFilePickerLauncher(FileKitType.File(listOf("pdf", "jpg", "jpeg", "png")), onResult = picked)

    TowAlongCard {
        TowAlongListItem(
            kind.label,
            supporting = chosen?.name ?: "Required",
            trailing = { TowAlongIcon(if (chosen != null) TowAlongIcons.Check else TowAlongIcons.Upload, null) },
            onClick = { asking = true },
        )
    }
    if (asking) {
        TowAlongBottomSheet(kind.label, { asking = false }) {
            TowAlongActionRow(TowAlongIcons.Upload, "Choose a photo", {
                asking = false
                photos.launch()
            })
            TowAlongActionRow(TowAlongIcons.List, "Choose a PDF or file", {
                asking = false
                files.launch()
            })
        }
    }
}

private val RADII = listOf(25, 50, 100, 150)

/** Far enough for any run in the province and its neighbours. */
private const val MAX_RADIUS_KM = 1000

/** How far around to be offered jobs: one of the usual distances, or one typed in. */
@Composable
private fun RadiusChoice(radiusKm: Int, onChoose: (Int) -> Unit) {
    var typing by remember { mutableStateOf(false) }
    val custom = radiusKm !in RADII
    // Null stands for "Custom", which shows the distance once one is in use.
    TowAlongChoiceGroup(
        RADII + null,
        radiusKm.takeIf { !custom && !typing },
        { it?.let { km -> "$km km" } ?: if (custom) "Custom: $radiusKm km" else "Custom" },
        { km ->
            typing = km == null
            if (km != null) onChoose(km)
        },
    )
    if (typing) {
        var typed by remember { mutableStateOf(if (custom) radiusKm.toString() else "") }
        val km = typed.toIntOrNull()?.takeIf { it in 1..MAX_RADIUS_KM }
        TowAlongTextField(
            typed, { typed = it.take(4) }, "Radius in km",
            helper = "From 1 to $MAX_RADIUS_KM km", keyboardType = KeyboardType.Number, digitsOnly = true,
        )
        // Saved on the button, not on each digit typed.
        TowAlongButton(
            "Use this radius",
            {
                typing = false
                onChoose(km!!)
            },
            variant = ButtonVariant.Outline, size = ButtonSize.Small, enabled = km != null,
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
        RadiusChoice(radius) { onIntent(DriveIntent.SetAvailability(at, it)) }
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
    }
}
