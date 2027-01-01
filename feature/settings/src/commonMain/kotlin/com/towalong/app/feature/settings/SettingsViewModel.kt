package com.towalong.app.feature.settings

import com.towalong.app.data.JobRepository
import com.towalong.app.data.LanguageSettings
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.ViewSettings
import com.towalong.app.model.Outcome
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

class SettingsViewModel(
    private val profiles: ProfileRepository,
    private val languages: LanguageSettings,
    private val views: ViewSettings,
    private val jobs: JobRepository,
) : MviViewModel<SettingsIntent, SettingsMutation, SettingsState, Nothing>(SettingsState()) {

    init {
        launch { views.jobsOnMap.collect { mutate(SettingsMutation.JobsViewPicked(it)) } }
        launch { languages.language.collect { mutate(SettingsMutation.LanguagePicked(it)) } }
        launch {
            profiles.observeProfile().collect { outcome ->
                val profile = (outcome as? Outcome.Success)?.value
                if (profile?.provider != null) {
                    launchOnce("jobs") {
                        jobs.observeMyJobs().collect { mine ->
                            // A list that didn't load says nothing about whether a job is still on.
                            if (mine is Outcome.Success) {
                                mutate(SettingsMutation.OnJob(mine.value.any { it.keepsBusy(profile.userId) }))
                            }
                        }
                    }
                }
                mutate(outcome.fold({ SettingsMutation.Loaded(it.provider) }, SettingsMutation::Failed))
            }
        }
    }

    override fun handle(intent: SettingsIntent) {
        when (intent) {
            is SettingsIntent.TruckChanged -> mutate(SettingsMutation.TruckPicked(intent.value))

            SettingsIntent.SaveTruck -> save()

            is SettingsIntent.ShowJobsOnMap -> views.showJobsOnMap(intent.onMap)

            is SettingsIntent.LanguageChanged -> languages.choose(intent.value)

            is SettingsIntent.SetTakingWork -> change("takingWork") { profiles.setTakingWork(intent.taking) }

            is SettingsIntent.SetAvailability -> change("availability") {
                profiles.setAvailability(intent.at, intent.radiusKm)
            }
        }
    }

    private fun change(key: String, action: suspend () -> Outcome<Unit>) {
        launchOnce(key) {
            val outcome = action()
            if (outcome is Outcome.Failure) mutate(SettingsMutation.Failed(outcome.error))
        }
    }

    private fun save() {
        val truck = state.value.truck
        if (truck == null || !state.value.canSave) return
        launchOnce("save") {
            mutate(SettingsMutation.Working)
            mutate(profiles.setTruck(truck).fold({ SettingsMutation.Saved }, SettingsMutation::Failed))
        }
    }

    override fun reduce(state: SettingsState, mutation: SettingsMutation): SettingsState = when (mutation) {
        is SettingsMutation.Loaded -> state.copy(
            loading = false,
            company = mutation.company,
            // A change not yet saved is kept.
            truck = state.truck.takeIf { it != state.company?.truck } ?: mutation.company?.truck,
        )

        // A change not yet saved is dropped: the job was taken with the truck as it was.
        is SettingsMutation.OnJob -> if (mutation.onJob) {
            state.copy(onJob = true, truck = state.company?.truck, saved = false)
        } else {
            state.copy(onJob = false)
        }

        is SettingsMutation.TruckPicked -> state.copy(truck = mutation.value, saved = false, error = null)

        is SettingsMutation.JobsViewPicked -> state.copy(jobsOnMap = mutation.onMap)

        is SettingsMutation.LanguagePicked -> state.copy(language = mutation.value)

        SettingsMutation.Working -> state.copy(busy = true, error = null)

        SettingsMutation.Saved -> state.copy(busy = false, saved = true)

        is SettingsMutation.Failed -> state.copy(loading = false, busy = false, error = mutation.error)
    }
}
