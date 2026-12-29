package com.towalong.app

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Session
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.mvi.MviViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest

/** What the app shows is decided by the session and the profile, never by navigation calls. */
sealed interface RootState {
    data object Loading : RootState
    data object SignedOut : RootState
    /** Signed in, but the account has no role or contact details yet. */
    data class NeedsProfile(val userId: String) : RootState
    /** A towing company and a customer get different apps. */
    data class Ready(val userId: String, val isCompany: Boolean) : RootState
    data class Unavailable(val error: AppError) : RootState
}

class RootViewModel(private val auth: AuthRepository, profiles: ProfileRepository) :
    MviViewModel<Nothing, RootState, RootState, Nothing>(RootState.Loading) {

    init {
        launch {
            @OptIn(ExperimentalCoroutinesApi::class)
            auth.session.collectLatest { session ->
                when (session) {
                    Session.Loading -> mutate(RootState.Loading)
                    Session.SignedOut -> mutate(RootState.SignedOut)
                    is Session.SignedIn -> profiles.observeProfile().collect { outcome ->
                        mutate(
                            when (outcome) {
                                is Outcome.Failure -> RootState.Unavailable(outcome.error)
                                is Outcome.Success ->
                                    if (outcome.value.isComplete) {
                                        RootState.Ready(session.userId, outcome.value.isCompany)
                                    } else {
                                        RootState.NeedsProfile(session.userId)
                                    }
                            },
                        )
                    }
                }
            }
        }
    }

    fun signOut() {
        launchOnce("signOut") { auth.signOut() }
    }

    override fun handle(intent: Nothing) = Unit

    override fun reduce(state: RootState, mutation: RootState): RootState =
        // A failed refresh must not throw a signed-in user off the screen they are using.
        if (mutation is RootState.Unavailable && state is RootState.Ready) state else mutation
}
