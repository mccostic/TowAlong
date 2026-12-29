package com.towalong.app

import androidx.compose.runtime.Composable

/** Remembered on the device: the onboarding is for people who have never signed in on it. */
internal interface Welcome {
    var isOver: Boolean
}

@Composable
internal expect fun rememberWelcome(): Welcome
