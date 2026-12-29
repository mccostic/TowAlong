package com.towalong.app.network

internal actual fun writeLog(isError: Boolean, tag: String, message: String) {
    println("${if (isError) "E" else "D"}/$tag: $message")
}
