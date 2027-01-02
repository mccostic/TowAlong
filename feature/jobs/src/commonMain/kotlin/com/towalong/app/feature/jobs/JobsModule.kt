package com.towalong.app.feature.jobs

import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val jobsModule = module {
    viewModelOf(::JobsViewModel)
    viewModelOf(::RequestsMapViewModel)
    viewModel { RatePromptViewModel(get(), get(), Clock.System) }
    viewModel { HistoryViewModel(get(), Clock.System, TimeZone.currentSystemDefault()) }
    viewModel { (jobId: String) -> JobDetailViewModel(jobId, get(), get(), get()) }
}
