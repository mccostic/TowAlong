package com.towalong.app

import androidx.compose.runtime.Composable

/** The version and build number, e.g. "2.5.0.1-payment(640065)", or null where the app doesn't say. */
@Composable
internal expect fun rememberBuildLabel(): String?
