package com.towalong.app.feature.jobs

import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.Job
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

data class RequestsMapState(
    /** Where the company says it is, and how far around it looks. */
    val at: Place? = null,
    val radiusKm: Int = 50,
    val located: Boolean = false,
    /** Null while loading. */
    val requests: List<Job>? = null,
    /** The request whose car was pressed. Pressing it again, or the map, puts it away. */
    val selectedId: String? = null,
    val error: AppError? = null,
) {
    val selected: Job? get() = requests?.firstOrNull { it.id == selectedId }
}

sealed interface RequestsMapIntent {
    data class Look(val at: Place?, val radiusKm: Int) : RequestsMapIntent
    data class Select(val jobId: String) : RequestsMapIntent
}

sealed interface RequestsMapMutation {
    data class Located(val at: Place?, val radiusKm: Int) : RequestsMapMutation
    data class Loaded(val requests: List<Job>) : RequestsMapMutation
    data class Selected(val jobId: String) : RequestsMapMutation
    data class Failed(val error: AppError) : RequestsMapMutation
}

class RequestsMapViewModel(
    jobs: JobRepository,
    private val profiles: ProfileRepository,
) : MviViewModel<RequestsMapIntent, RequestsMapMutation, RequestsMapState, Nothing>(RequestsMapState()) {

    init {
        launch {
            profiles.observeProfile().collect { outcome ->
                if (outcome is Outcome.Success) {
                    val provider = outcome.value.provider
                    mutate(RequestsMapMutation.Located(provider?.availableAt, provider?.availableRadiusKm ?: 50))
                }
            }
        }
        launch {
            jobs.observeNearbyJobs().collect { outcome ->
                if (outcome is Outcome.Failure) mutate(RequestsMapMutation.Loaded(emptyList()))
                mutate(outcome.fold(RequestsMapMutation::Loaded, RequestsMapMutation::Failed))
            }
        }
    }

    override fun handle(intent: RequestsMapIntent) {
        when (intent) {
            is RequestsMapIntent.Select -> mutate(RequestsMapMutation.Selected(intent.jobId))
            is RequestsMapIntent.Look -> launch {
                val outcome = profiles.setAvailability(intent.at, intent.radiusKm)
                if (outcome is Outcome.Failure) mutate(RequestsMapMutation.Failed(outcome.error))
            }
        }
    }

    override fun reduce(state: RequestsMapState, mutation: RequestsMapMutation): RequestsMapState = when (mutation) {
        is RequestsMapMutation.Located -> state.copy(at = mutation.at, radiusKm = mutation.radiusKm, located = true, error = null)
        is RequestsMapMutation.Loaded -> state.copy(requests = mutation.requests)
        is RequestsMapMutation.Selected -> state.copy(selectedId = mutation.jobId.takeIf { it != state.selectedId })
        is RequestsMapMutation.Failed -> state.copy(error = mutation.error)
    }
}
