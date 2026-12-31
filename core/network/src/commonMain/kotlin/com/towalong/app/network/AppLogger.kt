package com.towalong.app.network

/** Where the app writes what it is doing: Logcat on Android, the Xcode console on iOS. */
interface AppLogger {
    /** Shown in debug builds only. */
    fun debug(tag: String, message: String)

    /** Shown in every build, so never pass anything personal. */
    fun error(tag: String, message: String)
}

internal class PlatformLogger(private val debugging: Boolean) : AppLogger {
    override fun debug(tag: String, message: String) {
        if (debugging) writeLog(isError = false, tag, message)
    }

    override fun error(tag: String, message: String) = writeLog(isError = true, tag, message)
}

internal expect fun writeLog(isError: Boolean, tag: String, message: String)

private val SECRETS = Regex("""((?:access_token|api_key|apikey|key|token)=)[^&\s"'\]]+""", RegexOption.IGNORE_CASE)

/** Keys and tokens travel in URLs, which show up in request logs and in exception messages. */
internal fun redact(message: String): String = SECRETS.replace(message) { it.groupValues[1] + "***" }
