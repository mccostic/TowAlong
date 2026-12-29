package com.towalong.app.feature.auth

import com.towalong.app.model.AppError

enum class AuthMode { SIGN_IN, CREATE_ACCOUNT }

data class AuthState(
    val mode: AuthMode = AuthMode.SIGN_IN,
    val email: String = "",
    val password: String = "",
    val busy: Boolean = false,
    val resetSent: Boolean = false,
    val error: AppError? = null,
) {
    val canSubmit: Boolean get() = email.isNotBlank() && password.isNotEmpty()
}

sealed interface AuthIntent {
    data class ModeChanged(val mode: AuthMode) : AuthIntent
    data class EmailChanged(val value: String) : AuthIntent
    data class PasswordChanged(val value: String) : AuthIntent
    data object Submit : AuthIntent
    data object ResetPassword : AuthIntent
}

sealed interface AuthMutation {
    data class Mode(val mode: AuthMode) : AuthMutation
    data class Email(val value: String) : AuthMutation
    data class Password(val value: String) : AuthMutation
    data object Working : AuthMutation
    data object Done : AuthMutation
    data object ResetSent : AuthMutation
    data class Failed(val error: AppError) : AuthMutation
}
