package com.towalong.app.feature.jobs

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.Choices
import com.towalong.app.designsystem.ErrorText
import com.towalong.app.designsystem.Heading
import com.towalong.app.designsystem.Hint
import com.towalong.app.designsystem.JobCard
import com.towalong.app.designsystem.PrimaryButton
import com.towalong.app.designsystem.Screen
import com.towalong.app.designsystem.SecondaryButton
import com.towalong.app.designsystem.SectionCard
import com.towalong.app.designsystem.Title
import com.towalong.app.designsystem.label
import com.towalong.app.designsystem.routeLabel
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun JobsScreen(onOpenJob: (String) -> Unit, viewModel: JobsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Screen {
        Title("Your jobs")
        ErrorText(state.error)
        val jobs = state.jobs ?: return@Screen Hint("Loading…")
        if (jobs.isEmpty()) Hint("Nothing yet. Request a tow, or take a job from the Drive tab.")
        val (finished, active) = jobs.partition { it.status.isFinished }
        active.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
        if (finished.isNotEmpty()) Heading("Finished")
        finished.forEach { job -> JobCard(job) { onOpenJob(job.id) } }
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
    Screen {
        TextButton(onBack) { Text("Back") }
        ErrorText(state.error)
        val job = state.job ?: return@Screen Hint(if (state.loading) "Loading…" else "This job is no longer available.")
        Title(job.routeLabel)
        val bookingForMe = job.status == JobStatus.OPEN && job.offeredTo == state.userId
        Heading(if (bookingForMe) "Booking request for you" else job.status.label)
        Details(job)
        Actions(state, job, onIntent)
    }
}

@Composable
private fun Details(job: Job) {
    SectionCard {
        val vehicle = job.request.vehicle
        Text("${vehicle.vehicleClass.label}: ${vehicle.description}")
        Hint(if (vehicle.rolls) "Rolls" else "Does not roll: flatbed needed")
        Text(job.request.scheduledFor?.label() ?: "As soon as possible")
        if (job.request.note.isNotBlank()) Text(job.request.note)
    }
    job.contactPhone?.let { phone ->
        SectionCard {
            Heading(job.contactName ?: "Contact")
            Text(phone)
        }
    }
}

@Composable
private fun Actions(state: JobDetailState, job: Job, onIntent: (JobDetailIntent) -> Unit) {
    if (job.status == JobStatus.OPEN && !state.isCustomer) {
        PrimaryButton("Accept job", { onIntent(JobDetailIntent.Accept) }, busy = state.busy)
        if (job.offeredTo == state.userId) {
            SecondaryButton("Decline", { onIntent(JobDetailIntent.Decline) }, enabled = !state.busy)
        }
    }
    val next = job.status.next
    if (state.isAssignedProvider && next != null) {
        PrimaryButton("Mark: ${next.label}", { onIntent(JobDetailIntent.Advance) }, busy = state.busy)
    }
    if (state.isCustomer && job.status.customerCanCancel) {
        SecondaryButton("Cancel request", { onIntent(JobDetailIntent.Cancel) }, enabled = !state.busy)
    }
    if (state.isCustomer && job.status == JobStatus.DELIVERED) {
        Heading(if (job.rating == null) "Rate your tow" else "Your rating")
        Choices((1..5).toList(), job.rating, { "$it ★" }) {
            if (job.rating == null) onIntent(JobDetailIntent.Rate(it))
        }
    }
}
