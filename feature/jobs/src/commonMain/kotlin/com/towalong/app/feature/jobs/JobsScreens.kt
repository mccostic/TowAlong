package com.towalong.app.feature.jobs

import com.towalong.app.model.Availability
import com.towalong.app.designsystem.styles.ButtonSize
import androidx.compose.foundation.layout.ColumnScope
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongSkeletonListItem
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds
import androidx.compose.runtime.LaunchedEffect
import com.towalong.app.designsystem.patterns.message
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.components.TowAlongSkeletonButton
import com.towalong.app.designsystem.components.TowAlongSkeletonText
import com.towalong.app.designsystem.components.TowAlongLoading
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import com.towalong.app.designsystem.components.TowAlongPhoto
import com.towalong.app.designsystem.components.rememberPhotoPicker
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.maps.RouteDistance
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongCard
import com.towalong.app.designsystem.components.TowAlongDialog
import com.towalong.app.designsystem.components.TowAlongEmptyState
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongListItem
import com.towalong.app.designsystem.components.TowAlongRating
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.patterns.tone
import com.towalong.app.designsystem.routeLabel
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun JobsScreen(isCompany: Boolean, onOpenJob: (String) -> Unit, viewModel: JobsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TowAlongScaffold(topBar = { TowAlongTopBar(if (isCompany) "Jobs" else "Your jobs") }) {
        TowAlongScreen {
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
            if (isCompany && state.approved) {
                OpenNearby(state, onOpenJob)
                TowAlongDivider()
                TowAlongText("Your jobs", role = TextRole.Subtitle)
            }
            if (jobs.isEmpty()) {
                TowAlongEmptyState(
                    TowAlongIcons.List, "No jobs yet",
                    if (isCompany) "Jobs you accept and bookings for your truck show here." else "Tows you request show here.",
                )
            }
            val (finished, active) = jobs.partition { it.status.isFinished }
            active.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
            if (finished.isNotEmpty()) TowAlongText("Finished", role = TextRole.Subtitle)
            finished.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
        }
    }
}

/** What a company could take now, around where it said it is. */
@Composable
private fun OpenNearby(state: JobsState, onOpenJob: (String) -> Unit) {
    TowAlongText("Open nearby", role = TextRole.Subtitle)
    val at = state.at
    val nearby = state.nearby
    when {
        state.availability == Availability.NOT_AVAILABLE ->
            TowAlongText("You're set to not available. Change that on the Settings tab to be offered jobs.", muted = true)
        state.availability == Availability.ON_JOB ->
            TowAlongText("New jobs are paused while you're on one.", muted = true)
        at == null -> TowAlongText("Set where you are on the Settings tab to be offered jobs around there.", muted = true)
        nearby == null -> TowAlongLoading { JobCardSkeleton() }
        nearby.isEmpty() -> TowAlongText("No open jobs near ${at.name} yet.", muted = true)
        else -> nearby.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
    }
}

@Composable
fun JobDetailScreen(
    jobId: String,
    onBack: () -> Unit,
    viewModel: JobDetailViewModel = koinViewModel(key = jobId) { parametersOf(jobId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    JobDetailContent(state, onBack, viewModel::onIntent)
}

@Composable
internal fun JobDetailContent(state: JobDetailState, onBack: () -> Unit, onIntent: (JobDetailIntent) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar("Job", onBack = onBack) }) {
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
                    TowAlongEmptyState(TowAlongIcons.Info, "Not available", "This job is no longer available.")
                }
                return@TowAlongScreen
            }
            val bookingForMe = job.status == JobStatus.OPEN && job.offeredTo == state.userId
            TowAlongText(job.routeLabel, role = TextRole.Headline)
            TowAlongBadge(if (bookingForMe) "Booking request for you" else job.status.label, tone = job.status.tone)
            Details(job, state.pictures, state.missing)
            Actions(state, job, onIntent)
        }
    }
}

/** The route, the status, the details card and the first action. */
@Composable
private fun JobDetailSkeleton() {
    TowAlongLoading {
        TowAlongSkeletonText(0.75f, TextRole.Headline)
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
private fun Details(job: Job, pictures: Map<String, ByteArray>, missing: Set<String>) {
    TowAlongCard {
        val vehicles = job.request.vehicles
        vehicles.forEachIndexed { index, vehicle ->
            if (index > 0) TowAlongDivider()
            TowAlongText("${vehicle.vehicleClass.label}: ${vehicle.name}")
            TowAlongText("About ${vehicle.weightKg} kg", role = TextRole.BodySmall, muted = true)
            vehicle.size?.let { TowAlongText(it.label, role = TextRole.BodySmall, muted = true) }
            TowAlongText(vehicle.status.label)
            if (vehicle.problem.isNotBlank()) TowAlongText(vehicle.problem)
            val photos = job.photosOf(index)
            if (photos.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(TowAlong.spacing.sm)) {
                    photos.forEachIndexed { i, path ->
                        TowAlongPhoto(pictures[path], "${vehicle.name}, photo ${i + 1}", unavailable = path in missing)
                    }
                }
            }
        }
        if (vehicles.size > 1) {
            TowAlongDivider()
            TowAlongText("${vehicles.size} vehicles, ${vehicles.sumOf { it.weightKg }} kg altogether")
        }
        TowAlongText(job.request.scheduledFor?.label() ?: "As soon as possible")
        RouteDistance(job.request.pickup, job.request.dropoff)
        if (job.request.note.isNotBlank()) TowAlongText(job.request.note)
    }
    job.deliveryPhoto?.let { path ->
        TowAlongText("Delivery photo", role = TextRole.Subtitle)
        TowAlongPhoto(pictures[path], "Delivery photo", unavailable = path in missing)
    }
    Contact(job)
}

/** The other side's name and number, which arrive a moment after a job that has been taken. */
@Composable
private fun Contact(job: Job) {
    val phone = job.contactPhone
    if (phone != null) {
        TowAlongCard(variant = CardVariant.Highlighted) {
            val name = job.contactName ?: "Contact"
            TowAlongListItem(name, supporting = phone, leading = { TowAlongAvatar(name) })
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

/** The one thing that moves the job on. Delivery is brought up on arrival, and needs its photo. */
@Composable
private fun NextStep(state: JobDetailState, job: Job, onIntent: (JobDetailIntent) -> Unit) {
    val next = job.status.next ?: return
    if (next == JobStatus.DELIVERED && !state.arrived) {
        TowAlongButton(
            "Arrived at drop-off", { onIntent(JobDetailIntent.Arrive) }, Modifier.fillMaxWidth(), size = ButtonSize.Large,
        )
    } else if (next == JobStatus.DELIVERED) {
        TowAlongButton(
            "Confirm delivery", { onIntent(JobDetailIntent.Deliver) }, Modifier.fillMaxWidth(),
            size = ButtonSize.Large, loading = state.busy, enabled = state.proof != null,
        )
    } else {
        TowAlongButton(
            "Mark: ${next.label}", { onIntent(JobDetailIntent.Advance) }, Modifier.fillMaxWidth(),
            size = ButtonSize.Large, loading = state.busy,
        )
    }
}

@Composable
private fun Actions(state: JobDetailState, job: Job, onIntent: (JobDetailIntent) -> Unit) {
    var confirmingCancel by remember { mutableStateOf(false) }
    if (job.status == JobStatus.OPEN && !state.isCustomer) {
        TowAlongButton("Accept job", { onIntent(JobDetailIntent.Accept) }, Modifier.fillMaxWidth(), loading = state.busy)
        if (job.offeredTo == state.userId) {
            TowAlongButton(
                "Decline", { onIntent(JobDetailIntent.Decline) }, Modifier.fillMaxWidth(),
                variant = ButtonVariant.Outline, enabled = !state.busy,
            )
        }
    }
    val takeProof = rememberPhotoPicker("Where you left the vehicle") { onIntent(JobDetailIntent.TakeProof(it.first())) }
    if (state.isAssignedProvider && job.status.next == JobStatus.DELIVERED && state.arrived) {
        val several = job.request.vehicles.size > 1
        TowAlongText("Delivery", role = TextRole.Subtitle)
        TowAlongText(
            "To finish the job, add a photo of the ${if (several) "vehicles" else "vehicle"} where you left " +
                "${if (several) "them" else "it"}, then confirm the delivery.",
            muted = true,
        )
        val proof = state.proof
        if (proof != null) TowAlongPhoto(proof.bytes, "Delivery photo")
        TowAlongButton(
            if (proof == null) "Add delivery photo" else "Choose another", takeProof, Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline, icon = TowAlongIcons.Upload, enabled = !state.busy,
        )
    }
    if (state.isCustomer && job.status.customerCanCancel) {
        TowAlongButton(
            "Cancel request", { confirmingCancel = true }, Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline, enabled = !state.busy,
        )
    }
    if (confirmingCancel) {
        TowAlongDialog(
            title = "Cancel this request?",
            message = "Any truck that accepted it will see it as cancelled.",
            confirmLabel = "Yes, cancel it",
            onConfirm = {
                confirmingCancel = false
                onIntent(JobDetailIntent.Cancel)
            },
            onDismiss = { confirmingCancel = false },
            dismissLabel = "Keep it",
            destructive = true,
        )
    }
    if (state.isCustomer && job.status == JobStatus.DELIVERED) {
        TowAlongText(if (job.rating == null) "Rate your tow" else "Your rating", role = TextRole.Subtitle)
        TowAlongRating(
            job.rating ?: 0,
            onRate = if (job.rating == null) { stars -> onIntent(JobDetailIntent.Rate(stars)) } else null,
        )
    }
}
