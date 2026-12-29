package com.towalong.app.feature.jobs

import com.towalong.app.model.AppError
import com.towalong.app.model.Job

data class JobsState(val jobs: List<Job>? = null, val error: AppError? = null)

sealed interface JobsMutation {
    data class Loaded(val jobs: List<Job>) : JobsMutation
    data class Failed(val error: AppError) : JobsMutation
}

data class JobDetailState(
    val userId: String = "",
    val job: Job? = null,
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: AppError? = null,
) {
    val isCustomer: Boolean get() = job?.customerId == userId
    val isAssignedProvider: Boolean get() = job?.providerId == userId
}

sealed interface JobDetailIntent {
    data object Accept : JobDetailIntent
    data object Decline : JobDetailIntent
    data object Advance : JobDetailIntent
    data object Cancel : JobDetailIntent
    data class Rate(val stars: Int) : JobDetailIntent
}

sealed interface JobDetailMutation {
    data class Loaded(val userId: String, val job: Job?) : JobDetailMutation
    data object Working : JobDetailMutation
    data object Done : JobDetailMutation
    data class Failed(val error: AppError) : JobDetailMutation
}
