package com.towalong.app.feature.auth

import com.towalong.app.data.AuthRepository
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

/** No effects: signing in changes the session, and the app's root follows the session. */
class AuthViewModel(private val auth: AuthRepository) :
    MviViewModel<AuthIntent, AuthMutation, AuthState, Nothing>(AuthState()) {

    override fun handle(intent: AuthIntent) {
        when (intent) {
            is AuthIntent.EmailChanged -> mutate(AuthMutation.Email(intent.value))
            is AuthIntent.CodeChanged -> mutate(AuthMutation.Code(intent.value))
            AuthIntent.ChangeEmail -> mutate(AuthMutation.Restart)
            AuthIntent.Submit -> submit()
        }
    }

    private fun submit() = launchOnce("submit") {
        val current = state.value
        mutate(AuthMutation.Working)
        val outcome = if (current.codeSent) auth.verifyCode(current.email, current.code) else auth.sendCode(current.email)
        mutate(
            outcome.fold(
                onSuccess = { if (current.codeSent) AuthMutation.Verified else AuthMutation.CodeSent },
                onFailure = AuthMutation::Failed,
            ),
        )
    }

    override fun reduce(state: AuthState, mutation: AuthMutation): AuthState = when (mutation) {
        is AuthMutation.Email -> state.copy(email = mutation.value, error = null)
        is AuthMutation.Code -> state.copy(code = mutation.value.filter(Char::isDigit), error = null)
        AuthMutation.Working -> state.copy(busy = true, error = null)
        AuthMutation.CodeSent -> state.copy(busy = false, codeSent = true)
        AuthMutation.Verified -> state.copy(busy = false)
        is AuthMutation.Failed -> state.copy(busy = false, error = mutation.error)
        AuthMutation.Restart -> AuthState(email = state.email)
    }
}
