package com.towalong.app.designsystem.patterns

import androidx.compose.runtime.Composable
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAlert
import com.towalong.app.model.AppError

/** Shows nothing when there is no error. */
@Composable
fun AppErrorAlert(error: AppError?) {
    if (error != null) TowAlongAlert(error.message(), tone = Tone.Danger)
}

fun AppError.message(): String = when (this) {
    AppError.Network -> "No connection. Check your internet and try again."
    AppError.SignedOut -> "You've been signed out. Sign in again."
    AppError.NotAllowed -> "Your account can't do that yet."
    AppError.Conflict -> "That changed while you were looking. Check the latest status."
    is AppError.Invalid -> reason
    is AppError.Unexpected -> "Something went wrong. Try again."
}
