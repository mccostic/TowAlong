package com.towalong.app.feature.drive

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongActionRow
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongBottomSheet
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSegmentedChoice
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonField
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.TruckWeightChoice
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.maps.PlaceRouteFields
import com.towalong.app.maps.RoutePreview
import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.TruckType
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun DriveScreen(
    onBack: (() -> Unit)? = null,
    onOpenMap: () -> Unit = {},
    /** Customers waiting for an answer, which another feature shows. */
    bookings: @Composable () -> Unit = {},
    viewModel: DriveViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DriveContent(state, onBack, onOpenMap, viewModel::onIntent, bookings)
}

@Composable
internal fun DriveContent(
    state: DriveState,
    onBack: (() -> Unit)?,
    onOpenMap: () -> Unit,
    onIntent: (DriveIntent) -> Unit,
    bookings: @Composable () -> Unit = {},
) {
    val provider = state.provider
    val applying = provider == null || provider.mustApply
    TowAlongScaffold(topBar = {
        TowAlongTopBar(if (applying) stringResource(Res.string.register_title) else stringResource(Res.string.your_truck), onBack = onBack)
    }) {
        // Which form is showing, if any, decides the button at the bottom.
        val actions: (@Composable ColumnScope.() -> Unit)? = when {
            state.loading -> null

            applying -> {
                { SubmitApplication(state, onIntent) }
            }

            provider.status == ProviderStatus.APPROVED && state.availability == Availability.AVAILABLE &&
                state.trips?.isEmpty() == true -> {
                { ListTrip(state, onIntent) }
            }

            else -> null
        }
        val offDuty = !state.loading && provider?.status == ProviderStatus.APPROVED &&
            state.availability == Availability.NOT_AVAILABLE
        TowAlongScreen(actions = actions, centered = offDuty) {
            // Beside the button when there is one, otherwise at the top.
            if (actions == null) AppErrorBanner(state.error)
            if (state.loading) {
                DriveSkeleton()
                return@TowAlongScreen
            }
            if (provider == null || provider.mustApply) {
                if (provider?.status == ProviderStatus.REJECTED) {
                    TowAlongAlert(stringResource(Res.string.not_approved_alert), tone = Tone.Danger)
                }
                ApplicationForm(state, onIntent)
                return@TowAlongScreen
            }
            if (provider.status == ProviderStatus.APPROVED) {
                bookings()
                Dashboard(state, onOpenMap, onIntent)
            } else {
                TowAlongAlert(
                    stringResource(Res.string.in_review_alert),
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
        stringResource(Res.string.submit_approval),
        { onIntent(DriveIntent.Apply) },
        Modifier.fillMaxWidth(),
        size = ButtonSize.Large,
        loading = state.busy,
        enabled = state.application.isComplete,
    )
}

@Composable
private fun ListTrip(state: DriveState, onIntent: (DriveIntent) -> Unit) {
    AppErrorBanner(state.error)
    TowAlongButton(
        stringResource(Res.string.list_me),
        { onIntent(DriveIntent.PostTrip) },
        Modifier.fillMaxWidth(),
        size = ButtonSize.Large,
        loading = state.busy,
        enabled = state.tripForm.isComplete,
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

    TowAlongText(stringResource(Res.string.register_intro), muted = true)
    val registered = state.provider?.businessName
    if (registered == null) {
        TowAlongTextField(
            form.businessName,
            { edit(form.copy(businessName = it)) },
            stringResource(Res.string.business_name),
            helper = stringResource(Res.string.business_name_helper),
        )
    } else {
        TowAlongListItem(registered, supporting = stringResource(Res.string.business_name_fixed))
    }
    TowAlongText(stringResource(Res.string.truck), role = TextRole.Subtitle)
    TowAlongSegmentedChoice(TruckType.entries, form.truckType, { it.label }, { edit(form.copy(truckType = it)) })
    TowAlongText(stringResource(Res.string.heaviest_vehicle), role = TextRole.Subtitle)
    TruckWeightChoice(form.maxWeightKg) { edit(form.copy(maxWeightKg = it)) }
    TowAlongText(stringResource(Res.string.documents), role = TextRole.Subtitle)
    TowAlongText(stringResource(Res.string.documents_help), muted = true)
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
            supporting = chosen?.name ?: stringResource(Res.string.required),
            trailing = { TowAlongIcon(if (chosen != null) TowAlongIcons.Check else TowAlongIcons.Upload, null) },
            onClick = { asking = true },
        )
    }
    if (asking) {
        TowAlongBottomSheet(kind.label, { asking = false }) {
            TowAlongActionRow(TowAlongIcons.Upload, stringResource(Res.string.choose_photo), {
                asking = false
                photos.launch()
            })
            TowAlongActionRow(TowAlongIcons.List, stringResource(Res.string.choose_file), {
                asking = false
                files.launch()
            })
        }
    }
}

@Composable
private fun Dashboard(state: DriveState, onOpenMap: () -> Unit, onIntent: (DriveIntent) -> Unit) {
    val availability = state.availability
    when (availability) {
        Availability.NOT_AVAILABLE -> {
            OffDutyArtwork()
            TowAlongText(stringResource(Res.string.off_duty), Modifier.fillMaxWidth(), role = TextRole.Subtitle, align = TextAlign.Center)
            TowAlongText(
                stringResource(Res.string.off_duty_body),
                Modifier.fillMaxWidth(),
                muted = true,
                align = TextAlign.Center,
            )
            return
        }

        Availability.ON_JOB -> {
            TowAlongAlert(
                stringResource(Res.string.on_job_alert),
                tone = Tone.Info,
            )
            return
        }

        Availability.AVAILABLE -> Unit
    }
    TowAlongButton(
        stringResource(Res.string.requests_around_map),
        onOpenMap,
        Modifier.fillMaxWidth(),
        variant = ButtonVariant.Outline,
        icon = TowAlongIcons.Pin,
    )
    TowAlongText(stringResource(Res.string.heading_somewhere), role = TextRole.Subtitle)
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
            TowAlongText(stringResource(Res.string.youre_listed, listed.origin.name, listed.destination.name), role = TextRole.Subtitle)
            TowAlongText(stringResource(Res.string.listed_help), role = TextRole.BodySmall)
            TowAlongButton(
                stringResource(Res.string.stop_listing),
                { onIntent(DriveIntent.WithdrawTrip(listed.id)) },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Small,
                enabled = !state.busy,
            )
        }
    } else {
        val form = state.tripForm
        fun edit(changed: TripForm) = onIntent(DriveIntent.EditTrip(changed))

        TowAlongText(stringResource(Res.string.heading_intro), muted = true)
        PlaceRouteFields(
            stringResource(Res.string.leaving_from),
            stringResource(Res.string.choose_start),
            form.origin,
            stringResource(Res.string.heading_to),
            stringResource(Res.string.choose_destination),
            form.destination,
        ) { origin, destination -> edit(form.copy(origin = origin, destination = destination)) }
        RoutePreview(form.origin, form.destination)
        TowAlongTextField(
            form.price,
            { edit(form.copy(price = it)) },
            stringResource(Res.string.asking_price),
            keyboardType = KeyboardType.Number,
            digitsOnly = true,
        )
    }
}
