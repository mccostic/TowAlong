package com.towalong.app

import androidx.compose.runtime.Composable

/** Whether the phone can reach the internet, kept up to date as that changes. */
@Composable
internal expect fun rememberIsOnline(): Boolean
