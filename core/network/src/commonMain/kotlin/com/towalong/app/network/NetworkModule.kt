package com.towalong.app.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import org.koin.dsl.module

/** One logger and one client. [inspect] is added to it in a debug build only. */
fun networkModule(debugging: Boolean, inspect: HttpClientConfig<*>.() -> Unit = {}) = module {
    single<AppLogger> { PlatformLogger(debugging) }
    single<HttpClient> { HttpClientFactory(get(), logRequests = debugging, extras = if (debugging) inspect else ({})).create() }
}
