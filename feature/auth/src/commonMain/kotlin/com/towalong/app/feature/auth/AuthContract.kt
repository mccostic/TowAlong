package com.towalong.app.feature.auth

import com.towalong.app.model.AppError

data class AuthState(
    val email: String = "",
    val code: String = "",
    val codeSent: Boolean = false,
    val busy: Boolean = false,
    val error: AppError? = null,
)

sealed interface AuthIntent {
    data class EmailChanged(val value: String) : AuthIntent
    data class CodeChanged(val value: String) : AuthIntent
    data object Submit : AuthIntent
    data object ChangeEmail : AuthIntent
}

sealed interface AuthMutation {
    data class Email(val value: String) : AuthMutation
    data class Code(val value: String) : AuthMutation
    data object Working : AuthMutation
    data object CodeSent : AuthMutation
    data object Verified : AuthMutation
    data class Failed(val error: AppError) : AuthMutation
    data object Restart : AuthMutation
}
