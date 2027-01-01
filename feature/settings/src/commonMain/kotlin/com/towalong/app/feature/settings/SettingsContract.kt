package com.towalong.app.feature.settings

import com.towalong.app.model.AppError
import com.towalong.app.model.AppLanguage
import com.towalong.app.model.Place
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.Truck

data class SettingsState(
    /** The registered company; null if it hasn't applied yet. */
    val company: ProviderDetails? = null,
    /** Null while none has been chosen. */
    val language: AppLanguage? = null,
    /** Open jobs as a map rather than a list. */
    val jobsOnMap: Boolean = false,
    /** The truck as it stands in the form, until saved. */
    val truck: Truck? = null,
    /** With a job taken and not yet over, the truck stays as it was when it was taken. */
    val onJob: Boolean = false,
    /** Until the saved details arrive. */
    val loading: Boolean = true,
    val busy: Boolean = false,
    val saved: Boolean = false,
    val error: AppError? = null,
) {
    val canSave: Boolean
        get() = !onJob && truck != null && truck != company?.truck && truck.maxWeightKg in Truck.WEIGHT_KG
}

sealed interface SettingsIntent {
    data class TruckChanged(val value: Truck) : SettingsIntent
    data object SaveTruck : SettingsIntent
    data class ShowJobsOnMap(val onMap: Boolean) : SettingsIntent
    data class LanguageChanged(val value: AppLanguage) : SettingsIntent

    /** Saved as soon as switched. */
    data class SetTakingWork(val taking: Boolean) : SettingsIntent

    /** Where a company is taking "nearby now" jobs; a null town goes off duty. Saved as soon as chosen. */
    data class SetAvailability(val at: Place?, val radiusKm: Int) : SettingsIntent
}

sealed interface SettingsMutation {
    data class Loaded(val company: ProviderDetails?) : SettingsMutation
    data class TruckPicked(val value: Truck) : SettingsMutation
    data class OnJob(val onJob: Boolean) : SettingsMutation
    data class JobsViewPicked(val onMap: Boolean) : SettingsMutation
    data object Working : SettingsMutation
    data class LanguagePicked(val value: AppLanguage?) : SettingsMutation
    data object Saved : SettingsMutation
    data class Failed(val error: AppError) : SettingsMutation
}
