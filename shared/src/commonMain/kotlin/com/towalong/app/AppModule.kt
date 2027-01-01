package com.towalong.app

import androidx.compose.ui.text.intl.Locale
import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.KeyValueStore
import com.towalong.app.data.LanguageSettings
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Telemetry
import com.towalong.app.data.TripRepository
import com.towalong.app.data.ViewSettings
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.feature.account.accountModule
import com.towalong.app.feature.auth.authModule
import com.towalong.app.feature.drive.driveModule
import com.towalong.app.feature.jobs.jobsModule
import com.towalong.app.feature.request.requestModule
import com.towalong.app.feature.settings.settingsModule
import com.towalong.app.firebase.FirebaseBackend
import com.towalong.app.inspector.installNetworkInspector
import com.towalong.app.maps.MapsConfig
import com.towalong.app.maps.mapsModule
import com.towalong.app.network.networkModule
import kotlin.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.context.startKoin
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

/** True when the app has no Firebase configuration and keeps everything in memory. */
internal var demoMode = true
    private set

private val demoModule = module {
    single { DemoBackend(router = get()) } binds arrayOf(
        AuthRepository::class,
        ProfileRepository::class,
        TripRepository::class,
        JobRepository::class,
    )
}

/** Everything is kept in Firebase. */
private val firebaseModule = module {
    single {
        FirebaseBackend(get(), get(), get()).also { backend ->
            // Looked up when it runs: the choice of language belongs to another module.
            val languages = get<LanguageSettings>()
            val spoken = languages.language.map { if ((it?.tag ?: Locale.current.language) == "fr") "fr" else "en" }
            appScope.launch { backend.keepDeviceRegistered(spoken) }
        }
    }
    single<AuthRepository> { get<FirebaseBackend>().auth }
    single<ProfileRepository> { get<FirebaseBackend>().profiles }
    single<TripRepository> { get<FirebaseBackend>().trips }
    single<JobRepository> { get<FirebaseBackend>().jobs }
    single<Telemetry> { get<FirebaseBackend>().telemetry }
}

/** Lives as long as the app. */
private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

private val appModule = module {
    single<Clock> { Clock.System }
    viewModelOf(::RootViewModel)
}

private var started = false

internal fun initKoin(firebase: Boolean, maps: MapsConfig, debugging: Boolean = false, store: KeyValueStore? = null) {
    if (started) return
    started = true
    demoMode = !firebase
    startKoin {
        modules(
            appModule,
            module {
                single { LanguageSettings(store) }
                single { ViewSettings(store) }
            },
            networkModule(debugging) { installNetworkInspector() }, mapsModule(maps), if (firebase) firebaseModule else demoModule,
            authModule, accountModule, requestModule, jobsModule, driveModule, settingsModule,
        )
    }
}
