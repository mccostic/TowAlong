package com.towalong.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The job whose notification was just pressed, until the app has opened it. The platforms report the press
 * here, which may be before anyone has signed in or a screen is up.
 */
object NotificationTaps {
    private val pressed = MutableStateFlow<String?>(null)
    internal val jobId: StateFlow<String?> = pressed

    fun opened(jobId: String) {
        pressed.value = jobId
    }

    internal fun done() {
        pressed.value = null
    }
}
