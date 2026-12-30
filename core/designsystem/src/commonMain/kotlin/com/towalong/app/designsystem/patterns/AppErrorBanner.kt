package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongBanner
import com.towalong.app.model.AppError

/**
 * Says what went wrong in a banner at the top. Where the same error can come again without anything else
 * changing, use [onDismiss] to clear it, or it will not be said twice.
 */
@Composable
fun AppErrorBanner(error: AppError?, onDismiss: () -> Unit = {}) {
    TowAlongBanner(error?.message(), onDismiss, tone = Tone.Danger)
}

fun AppError.message(): String = when (this) {
    AppError.Network -> "No connection. Check your internet and try again."
    AppError.SignedOut -> "You've been signed out. Sign in again."
    AppError.NotAllowed -> "Your account can't do that yet."
    AppError.Conflict -> "That changed while you were looking. Check the latest status."
    is AppError.Invalid -> reason
    is AppError.Unexpected -> "Something went wrong. Try again."
}
