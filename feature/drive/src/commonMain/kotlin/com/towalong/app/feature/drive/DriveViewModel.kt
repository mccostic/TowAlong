package com.towalong.app.feature.drive

import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.TripDraft
import com.towalong.app.model.Truck
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel

class DriveViewModel(
    private val profiles: ProfileRepository,
    private val trips: TripRepository,
    jobs: JobRepository,
) : MviViewModel<DriveIntent, DriveMutation, DriveState, Nothing>(DriveState()) {

    init {
        launch {
            profiles.observeProfile().collect { outcome ->
                mutate(outcome.fold({ DriveMutation.ProviderLoaded(it.provider) }, DriveMutation::Failed))
            }
        }
        launch {
            trips.observeMyTrips().collect { outcome ->
                // A failed list is shown as empty, with the error, rather than loading for ever.
                if (outcome is Outcome.Failure) mutate(DriveMutation.TripsLoaded(emptyList()))
                mutate(outcome.fold(DriveMutation::TripsLoaded, DriveMutation::Failed))
            }
        }
        launch {
            jobs.observeNearbyJobs().collect { outcome ->
                if (outcome is Outcome.Failure) mutate(DriveMutation.NearbyLoaded(emptyList()))
                mutate(outcome.fold(DriveMutation::NearbyLoaded, DriveMutation::Failed))
            }
        }
    }

    override fun handle(intent: DriveIntent) {
        when (intent) {
            is DriveIntent.EditApplication -> mutate(DriveMutation.ApplicationEdited(intent.application))
            is DriveIntent.EditTrip -> mutate(DriveMutation.TripEdited(intent.form))
            DriveIntent.Apply -> apply()
            DriveIntent.PostTrip -> postTrip()
            is DriveIntent.Attach -> attach(intent)
            is DriveIntent.SetAvailability -> act { profiles.setAvailability(intent.at, intent.radiusKm) }
            is DriveIntent.WithdrawTrip -> act { trips.withdraw(intent.tripId) }
        }
    }

    private fun apply() {
        val form = state.value.application
        if (!form.isComplete) return
        act { profiles.applyAsProvider(form.businessName, Truck(form.truckType, form.maxWeightKg), form.documents) }
    }

    private fun attach(intent: DriveIntent.Attach) {
        val problem = intent.file.problem
        if (problem != null) {
            mutate(DriveMutation.Failed(AppError.Invalid(problem)))
            return
        }
        val form = state.value.application
        mutate(DriveMutation.ApplicationEdited(form.copy(documents = form.documents + (intent.kind to intent.file))))
    }

    private fun postTrip() {
        val form = state.value.tripForm
        if (!form.isComplete) return
        act(onSuccess = DriveMutation.TripPosted) {
            trips.post(TripDraft(form.origin!!, form.destination!!, form.price.toIntOrNull()))
        }
    }

    private fun act(onSuccess: DriveMutation = DriveMutation.Done, action: suspend () -> Outcome<Unit>) {
        launchOnce("action") {
            mutate(DriveMutation.Working)
            mutate(action().fold({ onSuccess }, DriveMutation::Failed))
        }
    }

    override fun reduce(state: DriveState, mutation: DriveMutation): DriveState = when (mutation) {
        is DriveMutation.ProviderLoaded -> state.copy(
            loading = false,
            provider = mutation.provider,
            application = prefilled(state.application, mutation.provider),
        )
        is DriveMutation.TripsLoaded -> state.copy(trips = mutation.trips)
        is DriveMutation.NearbyLoaded -> state.copy(nearby = mutation.jobs)
        is DriveMutation.ApplicationEdited -> state.copy(application = mutation.application, error = null)
        is DriveMutation.TripEdited -> state.copy(tripForm = mutation.form, error = null)
        DriveMutation.Working -> state.copy(busy = true, error = null)
        DriveMutation.Done -> state.copy(busy = false)
        DriveMutation.TripPosted -> state.copy(busy = false, tripForm = TripForm())
        is DriveMutation.Failed -> state.copy(loading = false, busy = false, error = mutation.error)
    }

    /** Someone sending their application again shouldn't have to retype it. */
    private fun prefilled(form: Application, provider: ProviderDetails?): Application =
        if (provider == null || form.businessName.isNotEmpty()) {
            form
        } else {
            form.copy(
                businessName = provider.businessName,
                truckType = provider.truck.type,
                maxWeightKg = provider.truck.maxWeightKg,
            )
        }
}
