package com.towalong.app.feature.request

import io.ktor.client.HttpClient
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val requestModule = module {
    single<VehicleCatalog> { VpicCatalog(HttpClient()) }
    viewModelOf(::RequestViewModel)
}
