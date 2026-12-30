package com.towalong.app.feature.request

import com.towalong.app.model.DocumentFile
import com.towalong.app.model.VehicleSize
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongPhoto
import com.towalong.app.designsystem.components.TowAlongRadioGroup
import com.towalong.app.designsystem.components.TowAlongSteps
import com.towalong.app.designsystem.components.rememberPhotoPicker
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.typicalWeightKg
import com.towalong.app.maps.RouteDistance
import com.towalong.app.model.TowRequest
import com.towalong.app.model.VehicleStatus
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDateTimeField
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongSelect
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.rememberNow
import com.towalong.app.designsystem.patterns.AppErrorBanner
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
    val step = state.step
    val back = { onIntent(RequestIntent.Back) }
    // The system's back gesture goes back a step, not out of the form.
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = step != RequestStep.ROUTE,
        onBackCompleted = back,
    )

    TowAlongScaffold(topBar = { TowAlongTopBar("Request a tow", onBack = back.takeIf { step != RequestStep.ROUTE }) }) {
        TowAlongSteps(step.ordinal, RequestStep.entries.map { it.title }, actions = { StepActions(state, onIntent) }) {
            when (RequestStep.entries[it]) {
                RequestStep.ROUTE -> RouteStep(state, onIntent)
                RequestStep.VEHICLE -> VehicleStep(state, onIntent)
                RequestStep.CONDITION -> ConditionStep(state, onIntent)
                RequestStep.EXTRAS -> ExtrasStep(state, onIntent)
                RequestStep.SUMMARY -> SummaryStep(state, onIntent)
            }
        }
    }
}

@Composable
private fun StepActions(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    AppErrorBanner(state.error) { onIntent(RequestIntent.DismissError) }
    val none = state.step == RequestStep.SUMMARY && state.matches?.isEmpty() == true
    TowAlongBanner(
        "No truck heading that way right now. Send your request to trucks near the pick-up.".takeIf { none },
        {}, tone = Tone.Info,
    )
    if (state.step != RequestStep.SUMMARY) {
        val ready = when (state.step) {
            RequestStep.ROUTE -> form.hasRoute
            RequestStep.VEHICLE -> form.hasVehicle && !state.specsLoading
            RequestStep.CONDITION -> form.hasCondition
            else -> true
        }
        if (state.step == RequestStep.CONDITION && form.added.size < TowRequest.MAX_VEHICLES - 1) {
            TowAlongButton(
                "Add another vehicle", { onIntent(RequestIntent.AddVehicle) }, Modifier.fillMaxWidth(),
                variant = ButtonVariant.Outline, enabled = ready && !state.specsLoading,
            )
        }
        TowAlongButton(
            "Continue", { onIntent(RequestIntent.Next) }, Modifier.fillMaxWidth(),
            size = ButtonSize.Large, enabled = ready,
        )
    } else if (state.matches == null) {
        TowAlongButton(
            "Find trucks heading that way", { onIntent(RequestIntent.Search) }, Modifier.fillMaxWidth(),
            size = ButtonSize.Large, loading = state.busy && !state.searching, enabled = form.isComplete && !state.busy,
        )
    } else {
        TowAlongButton(
            "Send to any truck nearby", { onIntent(RequestIntent.SendToNearby) }, Modifier.fillMaxWidth(),
            size = ButtonSize.Large, loading = state.busy, enabled = !state.busy,
        )
    }
}

@Composable
private fun RouteStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun edit(changed: RequestForm) = onIntent(RequestIntent.Edit(changed))
    PlaceRouteFields(
        "Pick-up", "Choose pick-up", form.pickup, "Drop-off", "Choose destination", form.dropoff,
    ) { pickup, dropoff -> edit(form.copy(pickup = pickup, dropoff = dropoff)) }
    RoutePreview(form.pickup, form.dropoff)
    RouteDistance(form.pickup, form.dropoff)
}

@Composable
private fun VehicleStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun edit(changed: RequestForm) = onIntent(RequestIntent.Edit(changed))
    val now by rememberNow()
    // Next year's models are on sale before the year starts.
    val years = remember(now) { (now.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).year + 1 downTo 1980).toList() }

    if (form.added.isNotEmpty()) {
        TowAlongText("Vehicle ${form.added.size + 1}", role = TextRole.Subtitle)
        TowAlongText("Already added: ${form.added.joinToString { it.vehicle.name }}", muted = true)
        TowAlongButton(
            "Don't add another", { onIntent(RequestIntent.RemoveVehicle(form.added.size)) },
            variant = ButtonVariant.Ghost, size = ButtonSize.Small,
        )
    }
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
    TowAlongSelect("Year", years, form.year, { it.toString() }, { edit(form.copy(year = it)) })
    if (form.make.isNotEmpty() && form.model.isNotEmpty() && form.year != null) Weight(state)
    VehiclePhotos(form, onIntent)
}

@Composable
private fun ConditionStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun edit(changed: RequestForm) = onIntent(RequestIntent.Edit(changed))
    // Time goes on while the form is being filled in, and what was chosen can fall behind it.
    val now by rememberNow()

    TowAlongDateTimeField(
        "When", form.scheduledFor, { edit(form.copy(scheduledFor = it)) }, now, emptyText = "As soon as possible",
    )
    TowAlongText("Condition", role = TextRole.Subtitle)
    TowAlongRadioGroup(VehicleStatus.entries, form.status, { it.label }, { edit(form.copy(status = it)) })
    TowAlongTextField(
        form.problem, { edit(form.copy(problem = it)) },
        "What's wrong (optional)",
        placeholder = "Flat battery, won't start…", singleLine = false, minLines = 2,
    )
}

/** The published curb weight of the model, or what is assumed when there is none. */
@Composable
private fun Weight(state: RequestState) {
    if (state.specsLoading) {
        TowAlongLoading { TowAlongSkeletonText(0.6f, TextRole.Subtitle) }
        return
    }
    val specs = state.specs
    TowAlongCard(variant = CardVariant.Highlighted) {
        if (specs == null) {
            TowAlongText("About ${state.form.vehicleClass.typicalWeightKg} kg", role = TextRole.Subtitle)
            TowAlongText("Typical for this kind of vehicle. No published weight was found.", role = TextRole.BodySmall)
        } else {
            TowAlongText("Net weight ${specs.weightKg} kg", role = TextRole.Subtitle)
            if (specs.lightestKg != specs.weightKg) {
                TowAlongText("Trims run from ${specs.lightestKg} kg; we plan for the heaviest.", role = TextRole.BodySmall)
            }
            specs.size?.let { TowAlongText(it.label, role = TextRole.BodySmall) }
        }
    }
}

/** The pictures of the vehicle in the fields, and of no other. */
@Composable
private fun VehiclePhotos(form: RequestForm, onIntent: (RequestIntent) -> Unit) {
    val addPhotos = rememberPhotoPicker("Photos of this vehicle", TowRequest.MAX_PHOTOS - form.photos.size) {
        onIntent(RequestIntent.AddPhotos(it))
    }

    TowAlongText("Photos of this vehicle (optional)", role = TextRole.Subtitle)
    TowAlongText("Up to ${TowRequest.MAX_PHOTOS}. They help the driver bring the right gear.", muted = true)
    if (form.photos.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.md)) {
            form.photos.forEachIndexed { index, photo ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TowAlongPhoto(photo.bytes, "Photo ${index + 1}")
                    TowAlongButton(
                        "Remove", { onIntent(RequestIntent.RemovePhoto(index)) },
                        variant = ButtonVariant.Ghost, size = ButtonSize.Small,
                    )
                }
            }
        }
    }
    if (form.photos.size < TowRequest.MAX_PHOTOS) {
        TowAlongButton(
            "Add photos", addPhotos, Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline, icon = TowAlongIcons.Upload,
        )
    }
}

@Composable
private fun ExtrasStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    TowAlongTextField(
        form.note, { onIntent(RequestIntent.Edit(form.copy(note = it.take(TowRequest.MAX_NOTE)))) },
        "Note for the driver (optional)",
        helper = "${form.note.length}/${TowRequest.MAX_NOTE}. No phone numbers needed: they're shared once a truck accepts.",
        singleLine = false, minLines = 3,
    )
}

@Composable
private fun SummaryStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun change(step: RequestStep) = onIntent(RequestIntent.GoTo(step))

    // Above the read-back, so they are in view when they arrive.
    if (state.searching) TowAlongLoading { repeat(2) { MatchCardSkeleton() } }
    state.matches?.let { matches ->
        if (matches.isNotEmpty()) TowAlongText("Trucks heading that way", role = TextRole.Subtitle)
        matches.forEach { MatchCard(it, state.busy, onIntent) }
    }

    Section("Pick-up and drop-off", { change(RequestStep.ROUTE) }) {
        TowAlongText("From: ${form.pickup?.name.orEmpty()}")
        TowAlongText("To: ${form.dropoff?.name.orEmpty()}")
        RouteDistance(form.pickup, form.dropoff)
    }
    Vehicles(state, onIntent)
    Section("When", { change(RequestStep.CONDITION) }) {
        TowAlongText(form.scheduledFor?.label() ?: "As soon as possible")
    }
    Section("Note for the driver", { change(RequestStep.EXTRAS) }) {
        if (form.note.isBlank()) TowAlongText("None added", muted = true) else TowAlongText(form.note)
    }
}

/** Every vehicle on the request, each of which can be changed or taken off, and a way to add one. */
@Composable
private fun Vehicles(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    val several = form.added.isNotEmpty()
    val last = form.added.size
    form.added.forEachIndexed { index, (vehicle, photos) ->
        VehicleCard(
            "Vehicle ${index + 1}", vehicle.name, vehicle.weightKg, published = false, vehicle.size,
            vehicle.status, vehicle.problem, photos,
            onEdit = { onIntent(RequestIntent.EditVehicle(index)) },
            onRemove = { onIntent(RequestIntent.RemoveVehicle(index)) },
        )
    }
    val weight = state.specs?.weightKg ?: form.vehicleClass.typicalWeightKg
    VehicleCard(
        if (several) "Vehicle ${last + 1}" else "Vehicle",
        "${form.year ?: ""} ${form.make} ${form.model}".trim(), weight, published = state.specs != null,
        state.specs?.size, form.status, form.problem, form.photos,
        onEdit = { onIntent(RequestIntent.EditVehicle(last)) },
        onRemove = { onIntent(RequestIntent.RemoveVehicle(last)) }.takeIf { several },
    )
    if (several) {
        TowAlongText(
            "${form.added.sumOf { it.vehicle.weightKg } + weight} kg altogether. Only a flatbed that can carry all of it can take this.",
            muted = true,
        )
    }
    if (form.added.size < TowRequest.MAX_VEHICLES - 1) {
        TowAlongButton(
            "Add another vehicle", { onIntent(RequestIntent.AddVehicle) }, Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline, icon = TowAlongIcons.Add, enabled = !state.busy && !state.specsLoading,
        )
    }
}

@Composable
private fun VehicleCard(
    title: String,
    name: String,
    weightKg: Int,
    published: Boolean,
    size: VehicleSize?,
    status: VehicleStatus?,
    problem: String,
    photos: List<DocumentFile>,
    onEdit: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    Section(title, onEdit) {
        TowAlongText(name)
        TowAlongText(if (published) "Net weight $weightKg kg" else "About $weightKg kg", role = TextRole.BodySmall, muted = true)
        size?.let { TowAlongText(it.label, role = TextRole.BodySmall, muted = true) }
        status?.let { TowAlongText(it.label) }
        if (problem.isNotBlank()) TowAlongText(problem)
        if (photos.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.sm)) {
                photos.forEachIndexed { index, photo -> TowAlongPhoto(photo.bytes, "Photo ${index + 1}") }
            }
        }
        if (onRemove != null) {
            TowAlongButton("Remove", onRemove, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        }
    }
}

/** One part of the request, read back with a way to change it. */
@Composable
private fun Section(title: String, onEdit: () -> Unit, content: @Composable () -> Unit) {
    TowAlongCard {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TowAlongText(title, Modifier.weight(1f), role = TextRole.Subtitle)
            TowAlongButton("Edit", onEdit, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        }
        content()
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
