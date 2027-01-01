package com.towalong.app.feature.request

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDateTimeField
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongPhoto
import com.towalong.app.designsystem.components.TowAlongRadioGroup
import com.towalong.app.designsystem.components.TowAlongRatingSummary
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScrollingChoices
import com.towalong.app.designsystem.components.TowAlongSegmentedControl
import com.towalong.app.designsystem.components.TowAlongSelect
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongSteps
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.components.rememberPhotoPicker
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.rememberNow
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.typicalWeightKg
import com.towalong.app.maps.PlaceRouteFields
import com.towalong.app.maps.RouteDistance
import com.towalong.app.maps.RoutePreview
import com.towalong.app.maps.TruckMark
import com.towalong.app.maps.TrucksMap
import com.towalong.app.maps.isTrucksMapShown
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Place
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripMatch
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import com.towalong.app.model.distanceKmTo
import com.towalong.app.mvi.CollectEffects
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun RequestScreen(
    onOpenJob: (String) -> Unit,
    /** An earlier job to start from, and the way back to it. */
    repeatJobId: String? = null,
    onLeave: (() -> Unit)? = null,
    viewModel: RequestViewModel = koinViewModel(),
) {
    LaunchedEffect(repeatJobId) {
        if (repeatJobId != null) viewModel.onIntent(RequestIntent.Repeat(repeatJobId))
    }
    val state by viewModel.state.collectAsStateWithLifecycle()
    CollectEffects(viewModel.effects) { effect ->
        when (effect) {
            is RequestEffect.OpenJob -> onOpenJob(effect.jobId)
        }
    }
    RequestContent(state, onLeave, viewModel::onIntent)
}

@Composable
internal fun RequestContent(state: RequestState, onLeave: (() -> Unit)?, onIntent: (RequestIntent) -> Unit) {
    val step = state.step
    val back = { onIntent(RequestIntent.Back) }
    // The system's back gesture goes back a step, not out of the form.
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = step != RequestStep.ROUTE,
        onBackCompleted = back,
    )

    TowAlongScaffold(topBar = {
        TowAlongTopBar(stringResource(step.title), onBack = back.takeIf { step != RequestStep.ROUTE } ?: onLeave)
    }) {
        TowAlongSteps(step.ordinal, RequestStep.entries.map { stringResource(it.title) }, actions = { StepActions(state, onIntent) }) {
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
        stringResource(Res.string.no_truck_heading).takeIf { none },
        {},
        tone = Tone.Info,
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
                stringResource(Res.string.add_vehicle),
                { onIntent(RequestIntent.AddVehicle) },
                Modifier.fillMaxWidth(),
                variant = ButtonVariant.Outline,
                enabled = ready && !state.specsLoading,
            )
        }
        TowAlongButton(
            stringResource(Res.string.continue_action),
            { onIntent(RequestIntent.Next) },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            enabled = ready,
        )
    } else if (state.matches == null) {
        TowAlongButton(
            stringResource(Res.string.find_trucks),
            { onIntent(RequestIntent.Search) },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            loading = state.busy && !state.searching,
            enabled = form.isComplete && !state.busy,
        )
    } else {
        TowAlongButton(
            stringResource(Res.string.send_nearby),
            { onIntent(RequestIntent.SendToNearby) },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            loading = state.busy,
            enabled = !state.busy,
        )
    }
}

@Composable
private fun RouteStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun edit(changed: RequestForm) = onIntent(RequestIntent.Edit(changed))
    PlaceRouteFields(
        stringResource(Res.string.pickup),
        stringResource(Res.string.choose_pickup),
        form.pickup,
        stringResource(Res.string.dropoff),
        stringResource(Res.string.choose_destination),
        form.dropoff,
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
        TowAlongText(stringResource(Res.string.vehicle_number, form.added.size + 1), role = TextRole.Subtitle)
        TowAlongText(stringResource(Res.string.already_added, form.added.joinToString { it.vehicle.name }), muted = true)
        TowAlongButton(
            stringResource(Res.string.dont_add),
            { onIntent(RequestIntent.RemoveVehicle(form.added.size)) },
            variant = ButtonVariant.Ghost,
            size = ButtonSize.Small,
        )
    }
    TowAlongScrollingChoices(VehicleClass.entries, form.vehicleClass, { it.label }, { edit(form.copy(vehicleClass = it)) })
    TowAlongSelect(
        stringResource(Res.string.make), state.makes.items, form.make.ifEmpty { null }, { it }, { edit(form.copy(make = it)) },
        custom = { it }, fullScreen = true, loading = state.makes.loading, message = state.makes.failure(),
        onOpen = { onIntent(RequestIntent.LoadMakes) },
    )
    TowAlongSelect(
        stringResource(Res.string.model), state.models.items, form.model.ifEmpty { null }, { it }, { edit(form.copy(model = it)) },
        placeholder = if (form.make.isEmpty()) stringResource(Res.string.make_first) else stringResource(Res.string.choose),
        enabled = form.make.isNotEmpty(),
        custom = { it }, fullScreen = true, loading = state.models.loading, message = state.models.failure(),
        onOpen = { onIntent(RequestIntent.LoadModels) },
    )
    TowAlongSelect(stringResource(Res.string.year), years, form.year, { it.toString() }, { edit(form.copy(year = it)) })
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
        stringResource(Res.string.when_label),
        form.scheduledFor,
        {
            edit(form.copy(scheduledFor = it))
        },
        now,
        emptyText = stringResource(Res.string.asap),
    )
    TowAlongText(stringResource(Res.string.condition), role = TextRole.Subtitle)
    TowAlongRadioGroup(VehicleStatus.entries, form.status, { it.label }, { edit(form.copy(status = it)) })
    TowAlongTextField(
        form.problem,
        { edit(form.copy(problem = it)) },
        stringResource(Res.string.whats_wrong),
        placeholder = stringResource(Res.string.whats_wrong_hint),
        singleLine = false,
        minLines = 2,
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
            TowAlongText(stringResource(Res.string.about_kg, state.form.vehicleClass.typicalWeightKg), role = TextRole.Subtitle)
            TowAlongText(stringResource(Res.string.typical_weight), role = TextRole.BodySmall)
        } else {
            TowAlongText(stringResource(Res.string.net_weight, specs.weightKg), role = TextRole.Subtitle)
            if (specs.lightestKg != specs.weightKg) {
                TowAlongText(stringResource(Res.string.trims_from, specs.lightestKg), role = TextRole.BodySmall)
            }
            specs.size?.let { TowAlongText(it.label, role = TextRole.BodySmall) }
        }
    }
}

/** The pictures of the vehicle in the fields, and of no other. */
@Composable
private fun VehiclePhotos(form: RequestForm, onIntent: (RequestIntent) -> Unit) {
    val addPhotos = rememberPhotoPicker(stringResource(Res.string.vehicle_photos), TowRequest.MAX_PHOTOS - form.photos.size) {
        onIntent(RequestIntent.AddPhotos(it))
    }

    TowAlongText(stringResource(Res.string.vehicle_photos_optional), role = TextRole.Subtitle)
    TowAlongText(stringResource(Res.string.photos_help, TowRequest.MAX_PHOTOS), muted = true)
    if (form.photos.isNotEmpty()) {
        Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.md)) {
            form.photos.forEachIndexed { index, photo ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TowAlongPhoto(photo.bytes, stringResource(Res.string.photo_number, index + 1))
                    TowAlongButton(
                        stringResource(Res.string.remove),
                        { onIntent(RequestIntent.RemovePhoto(index)) },
                        variant = ButtonVariant.Ghost,
                        size = ButtonSize.Small,
                    )
                }
            }
        }
    }
    if (form.photos.size < TowRequest.MAX_PHOTOS) {
        TowAlongButton(
            stringResource(Res.string.add_photos),
            addPhotos,
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            icon = TowAlongIcons.Upload,
        )
    }
}

@Composable
private fun ExtrasStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    TowAlongTextField(
        form.note,
        { onIntent(RequestIntent.Edit(form.copy(note = it.take(TowRequest.MAX_NOTE)))) },
        stringResource(Res.string.note_optional),
        helper = stringResource(Res.string.note_helper, form.note.length, TowRequest.MAX_NOTE),
        singleLine = false,
        minLines = 3,
    )
}

@Composable
private fun SummaryStep(state: RequestState, onIntent: (RequestIntent) -> Unit) {
    val form = state.form
    fun change(step: RequestStep) = onIntent(RequestIntent.GoTo(step))

    // Kept while the list of trucks changes under it.
    var view by remember { mutableStateOf(TrucksView.MAP) }
    var pickedId by remember { mutableStateOf<String?>(null) }

    // Above the read-back, so they are in view when they arrive.
    if (state.searching) TowAlongLoading { repeat(2) { MatchCardSkeleton() } }
    state.matches?.let { matches ->
        if (matches.isNotEmpty()) TowAlongText(stringResource(Res.string.trucks_that_way), role = TextRole.Subtitle)
        if (matches.isNotEmpty()) {
            // Without a map there is nothing to choose between: they are listed.
            val mapped = isTrucksMapShown()
            if (mapped) TowAlongSegmentedControl(TrucksView.entries, view, { it.label() }, { view = it })
            if (mapped && view == TrucksView.MAP) {
                val trucks = matches.map {
                    TruckMark(it.trip.id, it.trip.origin.location, it.trip.destination.location, it.trip.providerName)
                }
                TrucksMap(trucks, pickedId, { pickedId = it }) {}
                // The one pressed on the map; gone from here as soon as it is gone from there.
                val picked = matches.find { it.trip.id == pickedId }
                if (picked == null) {
                    TowAlongText(stringResource(Res.string.tap_a_truck), muted = true)
                } else {
                    MatchCard(picked, form, state.busy, onIntent)
                }
            } else {
                matches.forEach { MatchCard(it, form, state.busy, onIntent) }
            }
        }
    }

    Section(stringResource(Res.string.step_route), { change(RequestStep.ROUTE) }) {
        TowAlongText(stringResource(Res.string.from_place, form.pickup?.name.orEmpty()))
        TowAlongText(stringResource(Res.string.to_place, form.dropoff?.name.orEmpty()))
        RouteDistance(form.pickup, form.dropoff)
    }
    Vehicles(state, onIntent)
    Section(stringResource(Res.string.when_label), { change(RequestStep.CONDITION) }) {
        TowAlongText(form.scheduledFor?.label() ?: stringResource(Res.string.asap))
    }
    Section(stringResource(Res.string.step_note), { change(RequestStep.EXTRAS) }) {
        if (form.note.isBlank()) TowAlongText(stringResource(Res.string.none_added), muted = true) else TowAlongText(form.note)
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
            stringResource(Res.string.vehicle_number, index + 1), vehicle.name, vehicle.weightKg, published = false, vehicle.size,
            vehicle.status, vehicle.problem, photos,
            onEdit = { onIntent(RequestIntent.EditVehicle(index)) },
            onRemove = { onIntent(RequestIntent.RemoveVehicle(index)) },
        )
    }
    val weight = state.specs?.weightKg ?: form.vehicleClass.typicalWeightKg
    VehicleCard(
        if (several) stringResource(Res.string.vehicle_number, last + 1) else stringResource(Res.string.vehicle),
        "${form.year ?: ""} ${form.make} ${form.model}".trim(), weight, published = state.specs != null,
        state.specs?.size, form.status, form.problem, form.photos,
        onEdit = { onIntent(RequestIntent.EditVehicle(last)) },
        onRemove = { onIntent(RequestIntent.RemoveVehicle(last)) }.takeIf { several },
    )
    if (several) {
        TowAlongText(
            stringResource(Res.string.altogether, form.added.sumOf { it.vehicle.weightKg } + weight),
            muted = true,
        )
    }
    if (form.added.size < TowRequest.MAX_VEHICLES - 1) {
        TowAlongButton(
            stringResource(Res.string.add_vehicle),
            { onIntent(RequestIntent.AddVehicle) },
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            icon = TowAlongIcons.Add,
            enabled = !state.busy && !state.specsLoading,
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
        TowAlongText(
            if (published) stringResource(Res.string.net_weight, weightKg) else stringResource(Res.string.about_kg, weightKg),
            role = TextRole.BodySmall,
            muted = true,
        )
        size?.let { TowAlongText(it.label, role = TextRole.BodySmall, muted = true) }
        status?.let { TowAlongText(it.label) }
        if (problem.isNotBlank()) TowAlongText(problem)
        if (photos.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.sm)) {
                photos.forEachIndexed { index, photo -> TowAlongPhoto(photo.bytes, stringResource(Res.string.photo_number, index + 1)) }
            }
        }
        if (onRemove != null) {
            TowAlongButton(stringResource(Res.string.remove), onRemove, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        }
    }
}

/** One part of the request, read back with a way to change it. */
@Composable
private fun Section(title: String, onEdit: () -> Unit, content: @Composable () -> Unit) {
    TowAlongCard {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            TowAlongText(title, Modifier.weight(1f), role = TextRole.Subtitle)
            TowAlongButton(stringResource(Res.string.edit), onEdit, variant = ButtonVariant.Ghost, size = ButtonSize.Small)
        }
        content()
    }
}

/** The two ways of looking through the trucks heading that way. */
private enum class TrucksView { MAP, LIST }

@Composable
private fun TrucksView.label() = stringResource(if (this == TrucksView.MAP) Res.string.map else Res.string.list_view)

/** A listing saved without its town has the town of the customer's own [end] when the two are close enough to share it. */
private fun Place.town(end: Place?): String =
    city.ifEmpty { end?.takeIf { it.location.distanceKmTo(location) <= SAME_TOWN_KM }?.city.orEmpty() }.ifEmpty { name }

private const val SAME_TOWN_KM = 5.0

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
private fun MatchCard(match: TripMatch, form: RequestForm, busy: Boolean, onIntent: (RequestIntent) -> Unit) {
    val trip = match.trip
    TowAlongCard {
        TowAlongListItem(
            trip.providerName,
            supporting = stringResource(Res.string.match_summary, trip.truck.type.label, match.addedMinutes),
            leading = { TowAlongAvatar(trip.providerName) },
            trailing = { trip.priceCad?.let { TowAlongBadge(stringResource(Res.string.asking, it), tone = Tone.Success) } },
        )
        TowAlongRatingSummary(trip.rating.tenths, trip.rating.count)
        // Towns only: where a truck sets off and ends up can be someone's home.
        val from = trip.origin.town(form.pickup)
        val to = trip.destination.town(form.dropoff)
        TowAlongText(stringResource(Res.string.heading_now, from, to))
        TowAlongButton(stringResource(Res.string.book_truck), {
            onIntent(RequestIntent.Book(match))
        }, Modifier.fillMaxWidth(), enabled = !busy)
    }
}

@Composable
private fun Choices.failure() = if (failed) stringResource(Res.string.list_failed) else null
