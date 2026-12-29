package com.towalong.app.network

import android.util.Log

internal actual fun writeLog(isError: Boolean, tag: String, message: String) {
    // Logcat cuts a line off at about 4,000 characters, shorter than many response bodies.
    message.chunked(3500).forEach { if (isError) Log.e(tag, it) else Log.d(tag, it) }
}
