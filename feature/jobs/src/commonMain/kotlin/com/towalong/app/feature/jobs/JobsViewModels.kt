package com.towalong.app.feature.jobs

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.Session
import com.towalong.app.model.Outcome
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterIsInstance

class JobsViewModel(jobs: JobRepository) : MviViewModel<Nothing, JobsMutation, JobsState, Nothing>(JobsState()) {

    init {
        launch {
            jobs.observeMyJobs().collect { mutate(it.fold(JobsMutation::Loaded, JobsMutation::Failed)) }
        }
    }

    override fun handle(intent: Nothing) = Unit

    override fun reduce(state: JobsState, mutation: JobsMutation): JobsState = when (mutation) {
        is JobsMutation.Loaded -> JobsState(mutation.jobs)
        // Keep showing the last good list.
        is JobsMutation.Failed -> state.copy(error = mutation.error)
    }
}

class JobDetailViewModel(
    private val jobId: String,
    auth: AuthRepository,
    private val jobs: JobRepository,
) : MviViewModel<JobDetailIntent, JobDetailMutation, JobDetailState, Nothing>(JobDetailState()) {

    init {
        launch {
            // A job is either one of mine, or an open one nearby that I might take.
            combine(
                auth.session.filterIsInstance<Session.SignedIn>(),
                jobs.observeMyJobs(),
                jobs.observeNearbyJobs(),
            ) { session, mine, nearby ->
                val job = listOf(mine, nearby)
                    .filterIsInstance<Outcome.Success<List<com.towalong.app.model.Job>>>()
                    .flatMap { it.value }
                    .firstOrNull { it.id == jobId }
                if (job == null && mine is Outcome.Failure) {
                    JobDetailMutation.Failed(mine.error)
                } else {
                    JobDetailMutation.Loaded(session.userId, job)
                }
            }.collect(::mutate)
        }
    }

    override fun handle(intent: JobDetailIntent) {
        launchOnce("action") {
            mutate(JobDetailMutation.Working)
            val outcome = when (intent) {
                JobDetailIntent.Accept -> jobs.accept(jobId)
                JobDetailIntent.Decline -> jobs.decline(jobId)
                JobDetailIntent.Advance -> state.value.job?.status?.next?.let { jobs.advance(jobId, it) }
                JobDetailIntent.Cancel -> jobs.cancel(jobId)
                is JobDetailIntent.Rate -> jobs.rate(jobId, intent.stars)
            }
            mutate(outcome?.fold({ JobDetailMutation.Done }, JobDetailMutation::Failed) ?: JobDetailMutation.Done)
        }
    }

    override fun reduce(state: JobDetailState, mutation: JobDetailMutation): JobDetailState = when (mutation) {
        // A reload must not wipe the error from the action that just failed.
        is JobDetailMutation.Loaded -> state.copy(userId = mutation.userId, job = mutation.job, loading = false)
        JobDetailMutation.Working -> state.copy(busy = true, error = null)
        JobDetailMutation.Done -> state.copy(busy = false)
        is JobDetailMutation.Failed -> state.copy(busy = false, loading = false, error = mutation.error)
    }
}
