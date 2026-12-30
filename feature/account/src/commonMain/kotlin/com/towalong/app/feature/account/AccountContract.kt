package com.towalong.app.feature.account

import com.towalong.app.model.Truck
import com.towalong.app.model.Place
import com.towalong.app.model.AppError
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.Role

data class AccountState(
    val name: String = "",
    val phone: String = "",
    /** Editable only while the account is being set up. */
    val role: Role = Role.CUSTOMER,
    /** The registered company; null for customers, and for a company that hasn't applied yet. */
    val company: ProviderDetails? = null,
    /** The company's truck as it stands in the form, saved with the rest. */
    val truck: Truck? = null,
    /** Until the saved details arrive. */
    val loading: Boolean = true,
    val busy: Boolean = false,
    val saved: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean
        get() = name.isNotBlank() && phone.count(Char::isDigit) >= 10 && truck?.let { it.maxWeightKg in Truck.WEIGHT_KG } != false
}

sealed interface AccountIntent {
    data class NameChanged(val value: String) : AccountIntent
    data class PhoneChanged(val value: String) : AccountIntent
    data class TruckChanged(val value: Truck) : AccountIntent
    data class RoleChanged(val value: Role) : AccountIntent
    data object Save : AccountIntent
    /** Where a company is taking "nearby now" jobs; a null town goes off duty. Saved as soon as chosen. */
    data class SetAvailability(val at: Place?, val radiusKm: Int) : AccountIntent
    data object SignOut : AccountIntent
}

sealed interface AccountMutation {
    data object NothingToLoad : AccountMutation
    data class Loaded(val name: String, val phone: String, val role: Role?, val company: ProviderDetails? = null) : AccountMutation
    data class RolePicked(val value: Role) : AccountMutation
    data class Name(val value: String) : AccountMutation
    data class Phone(val value: String) : AccountMutation
    data class TruckPicked(val value: Truck) : AccountMutation
    data object Working : AccountMutation
    data object Saved : AccountMutation
    data class Failed(val error: AppError) : AccountMutation
}
