package com.towalong.app.feature.auth

import com.towalong.app.data.AuthRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

/** No effects: signing in changes the session, and the app's root follows the session. */
class AuthViewModel(private val auth: AuthRepository) :
    MviViewModel<AuthIntent, AuthMutation, AuthState, Nothing>(AuthState()) {

    override fun handle(intent: AuthIntent) {
        when (intent) {
            is AuthIntent.ModeChanged -> mutate(AuthMutation.Mode(intent.mode))
            is AuthIntent.EmailChanged -> mutate(AuthMutation.Email(intent.value))
            is AuthIntent.PasswordChanged -> mutate(AuthMutation.Password(intent.value))
            AuthIntent.Submit -> submit()
            AuthIntent.ResetPassword -> resetPassword()
        }
    }

    private fun submit() {
        val current = state.value
        if (!current.canSubmit) return
        launchOnce("submit") {
            mutate(AuthMutation.Working)
            val outcome = when (current.mode) {
                AuthMode.SIGN_IN -> auth.signIn(current.email, current.password)
                AuthMode.CREATE_ACCOUNT -> auth.signUp(current.email, current.password)
            }
            mutate(outcome.fold({ AuthMutation.Done }, AuthMutation::Failed))
        }
    }

    private fun resetPassword() {
        val email = state.value.email
        if (email.isBlank()) {
            mutate(AuthMutation.Failed(AppError.Invalid("Enter your email first")))
            return
        }
        launchOnce("reset") {
            mutate(AuthMutation.Working)
            mutate(auth.sendPasswordReset(email).fold({ AuthMutation.ResetSent }, AuthMutation::Failed))
        }
    }

    override fun reduce(state: AuthState, mutation: AuthMutation): AuthState = when (mutation) {
        is AuthMutation.Mode -> AuthState(mode = mutation.mode, email = state.email)
        is AuthMutation.Email -> state.copy(email = mutation.value, resetSent = false, error = null)
        is AuthMutation.Password -> state.copy(password = mutation.value, error = null)
        AuthMutation.Working -> state.copy(busy = true, resetSent = false, error = null)
        AuthMutation.Done -> state.copy(busy = false)
        AuthMutation.ResetSent -> state.copy(busy = false, resetSent = true)
        is AuthMutation.Failed -> state.copy(busy = false, error = mutation.error)
    }
}
