package com.towalong.app.feature.auth

import com.towalong.app.data.AuthRepository
import com.towalong.app.model.fold
import com.towalong.app.model.toE164
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/** No effects: signing in changes the session, and the app's root follows the session. */
class AuthViewModel(private val auth: AuthRepository) : MviViewModel<AuthIntent, AuthMutation, AuthState, Nothing>(AuthState()) {

    override fun handle(intent: AuthIntent) {
        when (intent) {
            is AuthIntent.PhoneChanged -> mutate(AuthMutation.Phone(intent.value))

            AuthIntent.SendCode -> toE164(state.value.phone)?.let(::send)

            is AuthIntent.CodeChanged -> {
                val before = state.value.code
                mutate(AuthMutation.Code(intent.value))
                // The sixth digit is the last thing to type, so don't make them press a button too.
                if (intent.value.length == CODE_LENGTH && intent.value != before) confirm()
            }

            AuthIntent.Confirm -> confirm()

            AuthIntent.Resend -> state.value.run { if (resendIn == 0) sentTo?.let(::send) }

            AuthIntent.ChangeNumber -> mutate(AuthMutation.Restart)

            AuthIntent.Google -> google()
        }
    }

    private fun send(phone: String) {
        if (state.value.busy != null) return
        launchOnce("send") {
            mutate(AuthMutation.Working(AuthWork.PHONE))
            auth.sendCode(phone).fold(
                {
                    mutate(AuthMutation.CodeSent(phone))
                    countDown()
                },
                { mutate(AuthMutation.Failed(it)) },
            )
        }
    }

    private fun countDown() = launchLatest("countdown") {
        for (left in RESEND_SECONDS downTo 1) {
            mutate(AuthMutation.ResendIn(left))
            delay(1.seconds)
        }
        mutate(AuthMutation.ResendIn(0))
    }

    private fun confirm() {
        val current = state.value
        if (!current.canConfirm) return
        launchOnce("confirm") {
            mutate(AuthMutation.Working(AuthWork.PHONE))
            mutate(auth.confirmCode(current.code).fold({ AuthMutation.Done }, AuthMutation::Failed))
        }
    }

    private fun google() {
        if (state.value.busy != null) return
        launchOnce("google") {
            mutate(AuthMutation.Working(AuthWork.GOOGLE))
            mutate(auth.signInWithGoogle().fold({ AuthMutation.Done }, AuthMutation::Failed))
        }
    }

    override fun reduce(state: AuthState, mutation: AuthMutation): AuthState = when (mutation) {
        is AuthMutation.Phone -> state.copy(phone = mutation.value, error = null)
        is AuthMutation.Code -> state.copy(code = mutation.value, error = null)
        is AuthMutation.Working -> state.copy(busy = mutation.on, error = null)
        is AuthMutation.CodeSent -> state.copy(busy = null, sentTo = mutation.to, code = "")
        is AuthMutation.ResendIn -> state.copy(resendIn = mutation.seconds)
        AuthMutation.Done -> state.copy(busy = null)
        AuthMutation.Restart -> AuthState(phone = state.phone)
        is AuthMutation.Failed -> state.copy(busy = null, error = mutation.error)
    }
}
