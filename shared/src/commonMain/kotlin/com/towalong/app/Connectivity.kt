package com.towalong.app

import androidx.compose.runtime.Composable

/**
 * Whether the phone can reach the internet, kept up to date as that changes. A new [attempt] looks afresh.
 */
@Composable
internal expect fun rememberIsOnline(attempt: Int): Boolean
