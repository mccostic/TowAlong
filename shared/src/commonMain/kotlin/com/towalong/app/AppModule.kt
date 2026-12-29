package com.towalong.app

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.feature.account.accountModule
import com.towalong.app.feature.auth.authModule
import com.towalong.app.feature.drive.driveModule
import com.towalong.app.feature.jobs.jobsModule
import com.towalong.app.feature.request.requestModule
import com.towalong.app.supabase.SupabaseBackend
import kotlin.time.Clock
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

private val repositories = arrayOf(
    AuthRepository::class,
    ProfileRepository::class,
    TripRepository::class,
    JobRepository::class,
)

internal val demoMode: Boolean =
    BackendConfig.SUPABASE_URL.isBlank() || BackendConfig.SUPABASE_ANON_KEY.isBlank()

private val appModule = module {
    // One object implements all four repositories; which one depends on whether Supabase is configured.
    if (demoMode) {
        single { DemoBackend() } binds repositories
    } else {
        single { SupabaseBackend(BackendConfig.SUPABASE_URL, BackendConfig.SUPABASE_ANON_KEY) } binds repositories
    }
    single<Clock> { Clock.System }
    viewModelOf(::RootViewModel)
}

private val koin by lazy {
    startKoin {
        modules(appModule, authModule, accountModule, requestModule, jobsModule, driveModule)
    }
}

internal fun initKoin() {
    koin
}
