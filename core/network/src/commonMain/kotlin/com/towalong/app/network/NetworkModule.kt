package com.towalong.app.network

import io.ktor.client.HttpClient
import org.koin.dsl.module

/** One logger and one HTTP client for the whole app. */
fun networkModule(debugging: Boolean) = module {
    single<AppLogger> { PlatformLogger(debugging) }
    single<HttpClient> { HttpClientFactory(get(), logRequests = debugging).create() }
}
