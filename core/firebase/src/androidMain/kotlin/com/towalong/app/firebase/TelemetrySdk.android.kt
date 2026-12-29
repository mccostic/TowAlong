package com.towalong.app.firebase

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.towalong.app.data.Telemetry

internal actual fun telemetrySdk(): Telemetry = object : Telemetry {
    private val analytics = FirebaseAnalytics.getInstance(appContext)
    private val crashlytics = FirebaseCrashlytics.getInstance()

    override fun identify(userId: String?) {
        analytics.setUserId(userId)
        crashlytics.setUserId(userId.orEmpty())
    }

    override fun event(name: String, params: Map<String, String>) {
        analytics.logEvent(name, Bundle().apply { params.forEach { (key, value) -> putString(key, value) } })
    }

    override fun error(message: String) = crashlytics.recordException(RuntimeException(message))
}
