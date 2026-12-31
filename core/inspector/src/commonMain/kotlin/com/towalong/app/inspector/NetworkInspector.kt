package com.towalong.app.inspector

import androidx.compose.runtime.Composable
import io.ktor.client.HttpClientConfig

/** Records each request and reply for [NetworkInspector] to show. For debug builds only. */
expect fun HttpClientConfig<*>.installNetworkInspector()

/** What has been recorded, on the phone itself. */
@Composable
expect fun NetworkInspector()
