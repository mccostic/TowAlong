package com.towalong.app.data

/** Analytics and crash reporting. Never pass names, phone numbers, emails or places. */
interface Telemetry {
    fun identify(userId: String?) {}
    fun event(name: String, params: Map<String, String> = emptyMap()) {}
    fun error(message: String) {}

    /** Used where there is nowhere to report to: demo mode and tests. */
    object None : Telemetry
}
