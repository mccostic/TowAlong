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
import com.towalong.app.firebase.FirebaseAuthRepository
import com.towalong.app.firebase.FirebaseProfileRepository
import com.towalong.app.model.Outcome
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

/** True when the app has no Firebase configuration and keeps everything in memory. */
internal var demoMode = true
    private set

private val demoModule = module {
    single { DemoBackend() } binds arrayOf(
        AuthRepository::class, ProfileRepository::class, TripRepository::class, JobRepository::class,
    )
}

/** Accounts and company profiles are in Firebase. Trips and jobs are still in memory on this device. */
private val firebaseModule = module {
    single<AuthRepository> { FirebaseAuthRepository() }
    single<ProfileRepository> { FirebaseProfileRepository() }
    single {
        val profiles = get<ProfileRepository>()
        DemoBackend(seed = false).also { local ->
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).launch {
                profiles.observeProfile().collect { if (it is Outcome.Success) local.follow(it.value) }
            }
        }
    } binds arrayOf(TripRepository::class, JobRepository::class)
}

private val appModule = module {
    single<Clock> { Clock.System }
    viewModelOf(::RootViewModel)
}

private var started = false

internal fun initKoin(firebase: Boolean) {
    if (started) return
    started = true
    demoMode = !firebase
    startKoin {
        modules(
            appModule, if (firebase) firebaseModule else demoModule,
            authModule, accountModule, requestModule, jobsModule, driveModule,
        )
    }
}
