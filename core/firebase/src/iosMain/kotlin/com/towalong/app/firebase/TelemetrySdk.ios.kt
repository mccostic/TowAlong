@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSError
import platform.Foundation.NSLocalizedDescriptionKey
import swiftPMImport.com.towalong.core.firebase.FIRAnalytics
import swiftPMImport.com.towalong.core.firebase.FIRCrashlytics

internal actual fun telemetrySdk(): Telemetry = object : Telemetry {
    private val crashlytics = FIRCrashlytics.crashlytics()

    override fun identify(userId: String?) {
        FIRAnalytics.setUserID(userId)
        crashlytics.setUserID(userId.orEmpty())
    }

    override fun event(name: String, params: Map<String, String>) {
        @Suppress("UNCHECKED_CAST")
        FIRAnalytics.logEventWithName(name, parameters = params as Map<Any?, *>)
    }

    override fun error(message: String) {
        crashlytics.recordError(
            NSError.errorWithDomain("com.towalong.app", code = 0, userInfo = mapOf<Any?, Any?>(NSLocalizedDescriptionKey to message)),
        )
    }
}
