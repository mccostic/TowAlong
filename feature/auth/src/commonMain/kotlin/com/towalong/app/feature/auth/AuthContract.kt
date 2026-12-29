package com.towalong.app.feature.auth

import com.towalong.app.model.AppError
import com.towalong.app.model.toE164

internal const val CODE_LENGTH = 6

/** How long before another message can be asked for. */
internal const val RESEND_SECONDS = 30

enum class AuthWork { PHONE, GOOGLE }

data class AuthState(
    val phone: String = "",
    /** The number a code went to; while set, the screen asks for the code. */
    val sentTo: String? = null,
    val code: String = "",
    val resendIn: Int = 0,
    val busy: AuthWork? = null,
    val error: AppError? = null,
) {
    val canSend: Boolean get() = toE164(phone) != null && busy == null
    val canConfirm: Boolean get() = code.length == CODE_LENGTH && busy == null
}

sealed interface AuthIntent {
    data class PhoneChanged(val value: String) : AuthIntent
    data object SendCode : AuthIntent
    data class CodeChanged(val value: String) : AuthIntent
    data object Confirm : AuthIntent
    data object Resend : AuthIntent
    data object ChangeNumber : AuthIntent
    data object Google : AuthIntent
}

sealed interface AuthMutation {
    data class Phone(val value: String) : AuthMutation
    data class Code(val value: String) : AuthMutation
    data class Working(val on: AuthWork) : AuthMutation
    data class CodeSent(val to: String) : AuthMutation
    data class ResendIn(val seconds: Int) : AuthMutation
    data object Done : AuthMutation
    data object Restart : AuthMutation
    data class Failed(val error: AppError) : AuthMutation
}
