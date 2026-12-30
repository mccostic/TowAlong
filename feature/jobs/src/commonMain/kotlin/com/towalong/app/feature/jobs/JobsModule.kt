package com.towalong.app.feature.jobs

import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val jobsModule = module {
    viewModelOf(::JobsViewModel)
    viewModelOf(::RequestsMapViewModel)
    viewModel { (jobId: String) -> JobDetailViewModel(jobId, get(), get()) }
}
