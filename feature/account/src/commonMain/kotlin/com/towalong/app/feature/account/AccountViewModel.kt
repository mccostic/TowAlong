package com.towalong.app.feature.account

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.model.Outcome
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

class AccountViewModel(private val auth: AuthRepository, private val profiles: ProfileRepository) :
    MviViewModel<AccountIntent, AccountMutation, AccountState, Nothing>(AccountState()) {

    init {
        // Kept up to date: a company's approval arrives while this screen is open.
        launch {
            profiles.observeProfile().collect { outcome ->
                val profile = (outcome as? Outcome.Success)?.value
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
            is AccountIntent.TruckChanged -> mutate(AccountMutation.TruckPicked(intent.value))
            is AccountIntent.RoleChanged -> mutate(AccountMutation.RolePicked(intent.value))
            AccountIntent.Save -> save()
            is AccountIntent.SetAvailability -> launchOnce("availability") {
                val outcome = profiles.setAvailability(intent.at, intent.radiusKm)
                if (outcome is Outcome.Failure) mutate(AccountMutation.Failed(outcome.error))
            }
            AccountIntent.SignOut -> launchOnce("signOut") { auth.signOut() }
        }
    }

    private fun save() {
        val current = state.value
        if (!current.canSave) return
        launchOnce("save") {
            mutate(AccountMutation.Working)
            var outcome = profiles.saveContact(current.name, current.phone, current.role)
            val truck = current.truck
            if (outcome is Outcome.Success && truck != null && truck != current.company?.truck) {
                outcome = profiles.setTruck(truck)
            }
            mutate(outcome.fold({ AccountMutation.Saved }, AccountMutation::Failed))
        }
    }

    override fun reduce(state: AccountState, mutation: AccountMutation): AccountState = when (mutation) {
        // A slow load must not overwrite what the user has started typing.
        AccountMutation.NothingToLoad -> state.copy(loading = false)
        is AccountMutation.Loaded -> state.copy(
            loading = false,
            name = state.name.ifEmpty { mutation.name },
            phone = state.phone.ifEmpty { mutation.phone },
            role = mutation.role ?: state.role,
            company = mutation.company,
            // Like the fields above, a change not yet saved is kept.
            truck = state.truck.takeIf { it != state.company?.truck } ?: mutation.company?.truck,
        )
        is AccountMutation.Name -> state.copy(name = mutation.value, saved = false, error = null)
        is AccountMutation.Phone -> state.copy(phone = mutation.value, saved = false, error = null)
        is AccountMutation.TruckPicked -> state.copy(truck = mutation.value, saved = false, error = null)
        is AccountMutation.RolePicked -> state.copy(role = mutation.value, error = null)
        AccountMutation.Working -> state.copy(busy = true, error = null)
        AccountMutation.Saved -> state.copy(busy = false, saved = true)
        is AccountMutation.Failed -> state.copy(busy = false, error = mutation.error)
    }
}
