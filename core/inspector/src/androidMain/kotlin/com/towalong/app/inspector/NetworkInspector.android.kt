package com.towalong.app.inspector

import androidx.compose.runtime.Composable
import io.ktor.client.HttpClientConfig
import io.ktor.http.HttpHeaders
import ro.cosminmihu.ktor.monitor.KtorMonitor
import ro.cosminmihu.ktor.monitor.KtorMonitorLogging

actual fun HttpClientConfig<*>.installNetworkInspector() {
    install(KtorMonitorLogging) {
        // The same keys the log leaves out. It can be shared from the phone, so none belong in it.
        sanitizeHeader { it == HttpHeaders.Authorization || it == "X-Goog-Api-Key" }
    }
}

@Composable
actual fun NetworkInspector() {
    KtorMonitor()
}
