package com.towalong.app.feature.account

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.ViewSettings
import com.towalong.app.model.Outcome
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

class AccountViewModel(
    private val auth: AuthRepository,
    private val profiles: ProfileRepository,
    private val jobs: JobRepository,
    private val views: ViewSettings,
) : MviViewModel<AccountIntent, AccountMutation, AccountState, Nothing>(AccountState(stopsOnMap = views.stopsOnMap.value)) {

    init {
        launch { views.stopsOnMap.collect { mutate(AccountMutation.StopsViewPicked(it)) } }
        // Kept up to date: a company's approval arrives while this screen is open.
        launch {
            profiles.observeProfile().collect { outcome ->
                val profile = (outcome as? Outcome.Success)?.value
                if (profile?.provider != null) {
                    launchOnce("rating") { jobs.observeRating(profile.userId).collect { mutate(AccountMutation.Rated(it)) } }
                }
                mutate(
                    if (profile == null) {
                        AccountMutation.NothingToLoad
                    } else {
                        AccountMutation.Loaded(profile.name, profile.phone, profile.role, profile.provider)
                    },
                )
            }
        }
    }

    override fun handle(intent: AccountIntent) {
        when (intent) {
            is AccountIntent.NameChanged -> mutate(AccountMutation.Name(intent.value))
            is AccountIntent.PhoneChanged -> mutate(AccountMutation.Phone(intent.value))
            is AccountIntent.RoleChanged -> mutate(AccountMutation.RolePicked(intent.value))
            AccountIntent.Save -> save()
            is AccountIntent.ShowStopsOnMap -> views.showStopsOnMap(intent.onMap)
            AccountIntent.SignOut -> launchOnce("signOut") { auth.signOut() }
        }
    }

    private fun save() {
        val current = state.value
        if (!current.canSave) return
        launchOnce("save") {
            mutate(AccountMutation.Working)
            val outcome = profiles.saveContact(current.name, current.phone, current.role)
            mutate(outcome.fold({ AccountMutation.Saved }, AccountMutation::Failed))
        }
    }

    override fun reduce(state: AccountState, mutation: AccountMutation): AccountState = when (mutation) {
        // A slow load must not overwrite what the user has started typing.
        AccountMutation.NothingToLoad -> state.copy(loading = false)

        is AccountMutation.Rated -> state.copy(rating = mutation.rating)

        is AccountMutation.StopsViewPicked -> state.copy(stopsOnMap = mutation.onMap)

        is AccountMutation.Loaded -> state.copy(
            loading = false,
            name = state.name.ifEmpty { mutation.name },
            phone = state.phone.ifEmpty { mutation.phone },
            role = mutation.role ?: state.role,
            company = mutation.company,
        )

        is AccountMutation.Name -> state.copy(name = mutation.value, saved = false, error = null)

        is AccountMutation.Phone -> state.copy(phone = mutation.value, saved = false, error = null)

        is AccountMutation.RolePicked -> state.copy(role = mutation.value, error = null)

        AccountMutation.Working -> state.copy(busy = true, error = null)

        AccountMutation.Saved -> state.copy(busy = false, saved = true)

        is AccountMutation.Failed -> state.copy(busy = false, error = mutation.error)
    }
}
