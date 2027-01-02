package com.towalong.app.feature.jobs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDialog
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongEmptyState
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongPhoto
import com.towalong.app.designsystem.components.TowAlongRating
import com.towalong.app.designsystem.components.TowAlongRatingSummary
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTextField
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.components.rememberPhotoPicker
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.patterns.message
import com.towalong.app.designsystem.patterns.tone
import com.towalong.app.designsystem.routeLabel
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.maps.AskToLocate
import com.towalong.app.maps.LiveTruckMap
import com.towalong.app.maps.RouteDistance
import com.towalong.app.maps.RoutePreview
import com.towalong.app.maps.StopsMap
import com.towalong.app.maps.isTrucksMapShown
import com.towalong.app.model.Availability
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.Stop
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

@Composable
fun JobsScreen(isCompany: Boolean, onOpenJob: (String) -> Unit, viewModel: JobsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // A company that could take a job now can look for one as a list or on a map.
    val canLook = isCompany && state.approved && state.availability == Availability.AVAILABLE
    // A booking waiting for an answer is only on the list, so the list shows then.
    val onMap = canLook && state.onMap && state.bookings.isEmpty() && state.stops.isEmpty()
    // With several stops to make, their map has the whole tab, and the list is a press away.
    val stopsMapped = state.stops.isNotEmpty() && state.stopsOnMap && isTrucksMapShown()
    var listed by rememberSaveable { mutableStateOf(false) }
    TowAlongScaffold(topBar = {
        TowAlongTopBar(if (isCompany) stringResource(Res.string.jobs_title) else stringResource(Res.string.your_jobs))
    }) {
        when {
            stopsMapped && !listed -> StopsView(isCompany, state, onOpenJob) { listed = true }
            onMap -> RequestsMap(onOpenJob, Modifier.fillMaxSize())
            else -> CurrentJobs(isCompany, state, onOpenJob, backToMap = { listed = false }.takeIf { stopsMapped })
        }
    }
}

/** What there is to do: bookings, what could be taken, and what is under way. Finished jobs are in the history. */
@Composable
private fun CurrentJobs(isCompany: Boolean, state: JobsState, onOpenJob: (String) -> Unit, backToMap: (() -> Unit)?) {
    TowAlongScreen {
        if (backToMap != null) {
            TowAlongButton(stringResource(Res.string.back_to_map), backToMap, variant = ButtonVariant.Secondary)
        }
        val jobs = state.jobs
        // With no list to show, the reason stays on the page.
        if (jobs != null) AppErrorBanner(state.error)
        if (jobs == null) {
            val error = state.error
            if (error == null) {
                TowAlongLoading { repeat(3) { JobCardSkeleton() } }
            } else {
                TowAlongAlert(error.message(), tone = Tone.Danger)
            }
            return@TowAlongScreen
        }
        // First, because a customer is waiting.
        Bookings(state, onOpenJob)
        val offered = isCompany && state.approved
        if (offered) OpenNearby(state, onOpenJob)
        // One that has only run out of time is over too.
        val current = jobs.filterNot { it.status.isFinished }
        // With several to get through, they show as stops in the order to make them.
        val stops = state.stops
        val others = current - state.bookings.toSet() - stops.map { it.job }.toSet()
        Stops(stops, onOpenJob)
        // A company has what it could take to look at, so with no jobs of its own nothing is said about them.
        if (offered && others.isNotEmpty()) {
            TowAlongDivider()
            TowAlongText(stringResource(Res.string.your_jobs), role = TextRole.Subtitle)
        }
        if (!offered && current.isEmpty()) {
            TowAlongEmptyState(
                TowAlongIcons.List,
                stringResource(Res.string.no_jobs),
                stringResource(Res.string.no_current_jobs_help),
            )
        }
        others.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
    }
}

@Composable
private fun Stops(stops: List<Stop>, onOpenJob: (String) -> Unit) {
    if (stops.isEmpty()) return
    TowAlongDivider()
    TowAlongText(stringResource(Res.string.your_stops), role = TextRole.Subtitle)
    // To order them from where the truck is.
    AskToLocate()
    stops.forEachIndexed { index, stop -> StopCard(stop, index, onOpenJob) }
}

/** The stops on a map that fills the tab, with what is picked on it, and the way to everything else, over the top. */
@Composable
private fun StopsView(isCompany: Boolean, state: JobsState, onOpenJob: (String) -> Unit, onList: () -> Unit) {
    val stops = state.stops
    AskToLocate()
    // A stop's card shows once its pin is pressed, and goes with a press elsewhere on the map. It is remembered by
    // what it is rather than its place, which changes as the truck moves.
    var picked by remember { mutableStateOf<String?>(null) }
    // What is on the list and not on the map.
    val offered = if (isCompany && state.approved) state.nearby.orEmpty().size else 0
    val others = state.jobs.orEmpty().filterNot { it.status.isFinished }.toSet() - stops.map { it.job }.toSet()
    Box(Modifier.fillMaxSize().clipToBounds()) {
        StopsMap(
            stops.map { it.place.location },
            state.truckAt,
            { pressed -> picked = pressed?.let { stops.getOrNull(it)?.key } },
            Modifier.fillMaxSize(),
        )
        Column(Modifier.padding(TowAlong.spacing.md), Arrangement.spacedBy(TowAlong.spacing.sm)) {
            AppErrorBanner(state.error)
            val more = offered + (others + state.bookings).size
            if (more > 0) {
                val label = if (state.bookings.isEmpty()) {
                    stringResource(Res.string.jobs_and_requests, more)
                } else {
                    stringResource(Res.string.booking_requests_count, state.bookings.size)
                }
                TowAlongButton(label, onList, size = ButtonSize.Small)
            }
            val index = stops.indexOfFirst { it.key == picked }
            if (index >= 0) StopCard(stops[index], index, onOpenJob)
        }
    }
}

@Composable
private fun StopCard(stop: Stop, index: Int, onOpenJob: (String) -> Unit) {
    val badge = stringResource(if (stop.isPickup) Res.string.stop_pickup else Res.string.stop_dropoff, index + 1)
    JobCard(stop.job, detail = stop.place.name, badge = badge) { onOpenJob(stop.job.id) }
}

/** The bookings waiting for this company's answer, for a screen other than [JobsScreen] to show. */
@Composable
fun BookingRequests(onOpenJob: (String) -> Unit, viewModel: JobsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Bookings(state, onOpenJob)
}

@Composable
private fun Bookings(state: JobsState, onOpenJob: (String) -> Unit) {
    if (state.bookings.isEmpty()) return
    TowAlongText(stringResource(Res.string.booking_requests), role = TextRole.Subtitle)
    state.bookings.forEach { job ->
        JobCard(job, badge = stringResource(Res.string.booking_for_you)) { onOpenJob(job.id) }
    }
}

/** What a company could take now, around where it said it is. */
@Composable
private fun OpenNearby(state: JobsState, onOpenJob: (String) -> Unit) {
    TowAlongText(stringResource(if (state.carrying) Res.string.open_on_way else Res.string.open_nearby), role = TextRole.Subtitle)
    val at = state.at
    val nearby = state.nearby
    when {
        state.availability == Availability.NOT_AVAILABLE ->
            TowAlongText(stringResource(Res.string.nearby_off), muted = true)

        state.availability == Availability.ON_JOB ->
            TowAlongText(stringResource(Res.string.nearby_busy), muted = true)

        at == null && !state.carrying -> TowAlongText(stringResource(Res.string.nearby_set_place), muted = true)

        nearby == null -> TowAlongLoading { JobCardSkeleton() }

        nearby.isEmpty() -> TowAlongText(
            if (state.carrying) {
                stringResource(Res.string.on_way_none)
            } else {
                stringResource(Res.string.nearby_none, at?.name.orEmpty())
            },
            muted = true,
        )

        else -> nearby.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
    }
}

@Composable
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit,
    onRequestAgain: (String) -> Unit,
    onOpenJob: (String) -> Unit,
    onNewRequest: () -> Unit,
    viewModel: JobDetailViewModel = koinViewModel(key = jobId) { parametersOf(jobId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    JobDetailContent(state, onBack, onRequestAgain, onOpenJob, onNewRequest, viewModel::onIntent)
}

@Composable
internal fun JobDetailContent(
    state: JobDetailState,
    onBack: () -> Unit,
    onRequestAgain: (String) -> Unit,
    onOpenJob: (String) -> Unit,
    onNewRequest: () -> Unit,
    onIntent: (JobDetailIntent) -> Unit,
) {
    // Back to the list, which no longer has it.
    LaunchedEffect(state.declined) { if (state.declined) onBack() }
    TowAlongScaffold(topBar = { TowAlongTopBar(stringResource(Res.string.job_title), onBack = onBack) }) {
        // The driver's next step stays at the bottom, in view however long the job is.
        val step: (@Composable ColumnScope.() -> Unit)? =
            state.job?.takeIf { state.isAssignedProvider && it.status.next != null }?.let { job ->
                { NextStep(state, job, onIntent) }
            }
        TowAlongScreen(actions = step) {
            AppErrorBanner(state.error) { onIntent(JobDetailIntent.DismissError) }
            val job = state.job
            if (job == null) {
                if (state.loading) {
                    JobDetailSkeleton()
                } else {
                    TowAlongEmptyState(
                        TowAlongIcons.Info,
                        stringResource(Res.string.not_available_title),
                        stringResource(Res.string.job_gone),
                    )
                }
                return@TowAlongScreen
            }
            val bookingForMe = job.status == JobStatus.OPEN && job.offeredTo == state.userId
            TowAlongText(job.routeLabel, role = TextRole.Subtitle, bold = true)
            TowAlongBadge(if (bookingForMe) stringResource(Res.string.booking_for_you) else job.status.label, tone = job.status.tone)
            if (state.isCustomer && job.canGoToAnyTruck) {
                if (job.status == JobStatus.DECLINED) {
                    TowAlongAlert(stringResource(Res.string.booking_declined), tone = Tone.Warning)
                } else {
                    TowAlongText(stringResource(Res.string.waiting_for_driver), muted = true)
                }
                TowAlongButton(
                    stringResource(Res.string.send_nearby),
                    { onIntent(JobDetailIntent.SendToAnyTruck) },
                    Modifier.fillMaxWidth(),
                    // The main thing to do once turned down; only a way out while still waiting.
                    variant = if (job.status == JobStatus.DECLINED) ButtonVariant.Primary else ButtonVariant.Outline,
                    loading = state.busy,
                )
            }
            if (state.isCustomer && job.stopsBefore > 0 && !job.status.isFinished) {
                TowAlongAlert(stringResource(Res.string.stops_before, job.stopsBefore), tone = Tone.Info)
            }
            // First, because choosing is what the job is waiting for.
            if (state.isCustomer && job.status == JobStatus.OPEN) Quotes(state, onIntent)
            if (job.status.isTracked) {
                val collecting = job.status == JobStatus.EN_ROUTE || job.status == JobStatus.AT_PICKUP
                val moving = job.status == JobStatus.EN_ROUTE || job.status == JobStatus.IN_TRANSIT
                LiveTruckMap(job.request.pickup, job.request.dropoff, collecting, moving, state.truck)
                if (state.truck == null && state.isCustomer) TowAlongText(stringResource(Res.string.waiting_for_truck), muted = true)
            } else if (!job.status.isFinished && (state.isCustomer || state.isAssignedProvider)) {
                // Nobody on the road yet: where it starts and where it is going. A truck that hasn't accepted gets no
                // map, which would show it the way to the pick-up.
                RoutePreview(job.request.pickup, job.request.dropoff)
            }
            Details(job, state.pictures, state.missing, state.companyRating)
            if (state.isCustomer && job.status == JobStatus.EXPIRED) {
                val replacement = state.replacement
                val replacementEnded = replacement?.status.let { it == JobStatus.EXPIRED || it == JobStatus.CANCELLED }
                when {
                    replacement != null && !replacementEnded -> {
                        TowAlongText(stringResource(Res.string.requested_again), muted = true)
                        TowAlongButton(
                            stringResource(Res.string.view_new_request),
                            {
                                onOpenJob(replacement.id)
                            },
                            Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Outline,
                        )
                    }

                    replacement == null && job.request.repeatOf == null -> {
                        TowAlongText(stringResource(Res.string.request_again_help), muted = true)
                        TowAlongButton(stringResource(Res.string.request_again), { onRequestAgain(job.id) }, Modifier.fillMaxWidth())
                    }

                    // Asked twice and still no truck: from here it is a new request.
                    else -> {
                        TowAlongText(stringResource(Res.string.start_new_request), muted = true)
                        TowAlongButton(stringResource(Res.string.new_request), onNewRequest, Modifier.fillMaxWidth())
                    }
                }
            }
            Actions(state, job, onIntent)
        }
    }
}

/** What the company would do the job for. Greyed out for one that has switched itself off, or is on another job. */
@Composable
private fun QuoteForm(state: JobDetailState, onIntent: (JobDetailIntent) -> Unit) {
    val sent = state.myQuote
    TowAlongText(stringResource(Res.string.your_quote), role = TextRole.Subtitle)
    if (sent != null) TowAlongText(stringResource(Res.string.quote_sent, sent.priceCad), muted = true)
    TowAlongTextField(
        state.price,
        { onIntent(JobDetailIntent.PriceChanged(it)) },
        stringResource(Res.string.quote_price),
        keyboardType = KeyboardType.Number,
        digitsOnly = true,
    )
    TowAlongTextField(
        state.note,
        { onIntent(JobDetailIntent.NoteChanged(it)) },
        stringResource(Res.string.quote_note),
        singleLine = false,
        minLines = 2,
    )
    TowAlongButton(
        stringResource(if (sent == null) Res.string.send_quote else Res.string.update_quote),
        { onIntent(JobDetailIntent.SendQuote) },
        Modifier.fillMaxWidth(),
        loading = state.busy,
        enabled = state.canQuote,
    )
    if (sent != null) {
        TowAlongButton(
            stringResource(Res.string.withdraw_quote),
            { onIntent(JobDetailIntent.WithdrawQuote) },
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            enabled = !state.busy,
        )
    }
}

/** What each company would charge, for the customer to choose from. */
@Composable
private fun Quotes(state: JobDetailState, onIntent: (JobDetailIntent) -> Unit) {
    var choosing by remember { mutableStateOf<Quote?>(null) }
    TowAlongText(stringResource(Res.string.quotes_title), role = TextRole.Subtitle)
    if (state.quotes.isEmpty()) TowAlongText(stringResource(Res.string.no_quotes), muted = true)
    state.quotes.forEach { quote ->
        TowAlongCard {
            TowAlongText(stringResource(Res.string.price_cad, quote.priceCad), role = TextRole.Title)
            TowAlongText(quote.company)
            state.quoteRatings[quote.providerId]?.let { TowAlongRatingSummary(it.tenths, it.count) }
            if (quote.note.isNotBlank()) TowAlongText(quote.note, muted = true)
            TowAlongButton(
                stringResource(Res.string.accept_quote),
                { choosing = quote },
                Modifier.fillMaxWidth(),
                enabled = !state.busy,
            )
        }
    }
    choosing?.let { quote ->
        TowAlongDialog(
            title = stringResource(Res.string.accept_quote_title),
            message = stringResource(Res.string.accept_quote_body, quote.company, quote.priceCad),
            confirmLabel = stringResource(Res.string.accept_quote),
            onConfirm = {
                choosing = null
                onIntent(JobDetailIntent.AcceptQuote(quote))
            },
            onDismiss = { choosing = null },
        )
    }
}

/** The route, the status, the details card and the first action. */
@Composable
private fun JobDetailSkeleton() {
    TowAlongLoading {
        TowAlongSkeletonText(0.75f, TextRole.Subtitle)
        TowAlongSkeletonText(0.3f, TextRole.Label)
        TowAlongCard {
            TowAlongSkeletonText(0.5f)
            TowAlongSkeletonText(0.65f)
            TowAlongSkeletonText(0.4f, TextRole.BodySmall)
            TowAlongSkeletonText(0.45f)
        }
        TowAlongSkeletonButton()
    }
}

@Composable
private fun Details(job: Job, pictures: Map<String, ByteArray>, missing: Set<String>, companyRating: Rating?) {
    TowAlongCard {
        val vehicles = job.request.vehicles
        vehicles.forEachIndexed { index, vehicle ->
            if (index > 0) TowAlongDivider()
            TowAlongText(stringResource(Res.string.class_and_name, vehicle.vehicleClass.label, vehicle.name))
            TowAlongText(stringResource(Res.string.about_kg, vehicle.weightKg), role = TextRole.BodySmall, muted = true)
            vehicle.size?.let { TowAlongText(it.label, role = TextRole.BodySmall, muted = true) }
            TowAlongText(vehicle.status.label)
            if (vehicle.problem.isNotBlank()) TowAlongText(vehicle.problem)
            val photos = job.photosOf(index)
            if (photos.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.sm)) {
                    photos.forEachIndexed { i, path ->
                        TowAlongPhoto(
                            pictures[path],
                            stringResource(Res.string.vehicle_photo_named, vehicle.name, i + 1),
                            unavailable =
                                path in missing,
                        )
                    }
                }
            }
        }
        if (vehicles.size > 1) {
            TowAlongDivider()
            TowAlongText(stringResource(Res.string.vehicles_total, vehicles.size, vehicles.sumOf { it.weightKg }))
        }
        job.priceCad?.let { TowAlongText(stringResource(Res.string.agreed_price, it), role = TextRole.Subtitle) }
        TowAlongText(job.request.scheduledFor?.label() ?: stringResource(Res.string.asap))
        RouteDistance(job.request.pickup, job.request.dropoff)
        if (job.request.note.isNotBlank()) TowAlongText(job.request.note)
    }
    job.deliveryPhoto?.let { path ->
        TowAlongText(stringResource(Res.string.delivery_photo), role = TextRole.Subtitle)
        TowAlongPhoto(pictures[path], stringResource(Res.string.delivery_photo), unavailable = path in missing)
    }
    Contact(job, companyRating)
}

/** The other side's name and number, which arrive a moment after a job that has been taken. */
@Composable
private fun Contact(job: Job, companyRating: Rating?) {
    val name = job.contactName
    val phone = job.contactPhone
    // A truck has the customer's name before it has their number.
    if ((name != null || phone != null) && job.status != JobStatus.CANCELLED) {
        TowAlongCard(variant = CardVariant.Highlighted) {
            val shown = name ?: stringResource(Res.string.contact)
            TowAlongListItem(shown, supporting = phone, leading = { TowAlongAvatar(shown) })
            companyRating?.let { TowAlongRatingSummary(it.tenths, it.count) }
        }
        return
    }
    if (job.providerId == null || job.status == JobStatus.CANCELLED) return
    // One that can't be had doesn't arrive at all, so the placeholder gives up.
    var waited by remember(job.id) { mutableStateOf(false) }
    LaunchedEffect(job.id) {
        delay(CONTACT_WAIT)
        waited = true
    }
    if (!waited) {
        TowAlongLoading { TowAlongCard { TowAlongSkeletonListItem(leading = true, supporting = true) } }
    }
}

private val CONTACT_WAIT = 10.seconds

/** The one thing that moves the job on. Delivering, the last, needs its photo. */
@Composable
private fun NextStep(state: JobDetailState, job: Job, onIntent: (JobDetailIntent) -> Unit) {
    val next = job.status.next ?: return
    if (next == JobStatus.DELIVERED) {
        TowAlongButton(
            stringResource(Res.string.confirm_delivery),
            { onIntent(JobDetailIntent.Deliver) },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            loading = state.busy,
            enabled = state.proof != null,
        )
    } else {
        val label = when (next) {
            JobStatus.IN_TRANSIT -> stringResource(Res.string.head_to_dropoff)
            JobStatus.ARRIVED -> stringResource(Res.string.arrived)
            else -> stringResource(Res.string.mark_as, next.label)
        }
        TowAlongButton(
            label,
            { onIntent(JobDetailIntent.Advance) },
            Modifier.fillMaxWidth(),
            size = ButtonSize.Large,
            loading = state.busy,
        )
    }
}

@Composable
private fun Actions(state: JobDetailState, job: Job, onIntent: (JobDetailIntent) -> Unit) {
    var confirmingCancel by remember { mutableStateOf(false) }
    if (job.status == JobStatus.OPEN && !state.isCustomer) {
        QuoteForm(state, onIntent)
        if (job.offeredTo == state.userId) {
            TowAlongButton(
                stringResource(Res.string.decline),
                { onIntent(JobDetailIntent.Decline) },
                Modifier.fillMaxWidth(),
                variant = ButtonVariant.Outline,
                enabled = !state.busy,
            )
        }
    }
    val takeProof = rememberPhotoPicker(stringResource(Res.string.proof_title)) { onIntent(JobDetailIntent.TakeProof(it.first())) }
    if (state.isAssignedProvider && job.status == JobStatus.ARRIVED) {
        val several = job.request.vehicles.size > 1
        TowAlongText(stringResource(Res.string.delivery), role = TextRole.Subtitle)
        TowAlongText(
            if (several) stringResource(Res.string.delivery_help_many) else stringResource(Res.string.delivery_help_one),
            muted = true,
        )
        val proof = state.proof
        if (proof != null) TowAlongPhoto(proof.bytes, stringResource(Res.string.delivery_photo))
        TowAlongButton(
            if (proof ==
                null
            ) {
                stringResource(Res.string.add_delivery_photo)
            } else {
                stringResource(Res.string.choose_another)
            },
            takeProof,
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            icon = TowAlongIcons.Upload,
            enabled = !state.busy,
        )
    }
    if (state.isCustomer && job.status.customerCanCancel) {
        TowAlongButton(
            stringResource(Res.string.cancel_request),
            { confirmingCancel = true },
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
            enabled = !state.busy,
        )
    }
    if (confirmingCancel) {
        TowAlongDialog(
            title = stringResource(Res.string.cancel_title),
            message = stringResource(Res.string.cancel_body),
            confirmLabel = stringResource(Res.string.cancel_confirm),
            onConfirm = {
                confirmingCancel = false
                onIntent(JobDetailIntent.Cancel)
            },
            onDismiss = { confirmingCancel = false },
            dismissLabel = stringResource(Res.string.keep_it),
            destructive = true,
        )
    }
    if (state.isCustomer && job.status == JobStatus.DELIVERED) {
        TowAlongText(
            if (job.rating ==
                null
            ) {
                stringResource(Res.string.rate_tow)
            } else {
                stringResource(Res.string.your_rating)
            },
            role = TextRole.Subtitle,
        )
        TowAlongRating(
            job.rating ?: 0,
            onRate = if (job.rating == null) { stars -> onIntent(JobDetailIntent.Rate(stars)) } else null,
        )
    }
}
