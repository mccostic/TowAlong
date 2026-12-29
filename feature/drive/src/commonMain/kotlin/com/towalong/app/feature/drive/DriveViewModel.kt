package com.towalong.app.feature.drive

import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.designsystem.timeOn
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.TripDraft
import com.towalong.app.model.Truck
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock

class DriveViewModel(
    private val profiles: ProfileRepository,
    private val trips: TripRepository,
    jobs: JobRepository,
    private val clock: Clock,
) : MviViewModel<DriveIntent, DriveMutation, DriveState, Nothing>(DriveState()) {

    init {
        launch {
            profiles.observeProfile().collect { outcome ->
                mutate(outcome.fold({ DriveMutation.ProviderLoaded(it.provider) }, DriveMutation::Failed))
            }
        }
        launch {
            trips.observeMyTrips().collect { mutate(it.fold(DriveMutation::TripsLoaded, DriveMutation::Failed)) }
        }
        launch {
            jobs.observeNearbyJobs().collect { mutate(it.fold(DriveMutation::NearbyLoaded, DriveMutation::Failed)) }
        }
    }

    override fun handle(intent: DriveIntent) {
        when (intent) {
            is DriveIntent.EditApplication -> mutate(DriveMutation.ApplicationEdited(intent.application))
            is DriveIntent.EditTrip -> mutate(DriveMutation.TripEdited(intent.form))
            DriveIntent.Apply -> apply()
            DriveIntent.PostTrip -> postTrip()
            is DriveIntent.Upload -> act { profiles.uploadDocument(intent.kind, intent.fileName, intent.bytes) }
            is DriveIntent.SetAvailability -> act { profiles.setAvailability(intent.at, intent.radiusKm) }
            is DriveIntent.WithdrawTrip -> act { trips.withdraw(intent.tripId) }
        }
    }

    private fun apply() {
        val form = state.value.application
        if (form.businessName.isBlank()) return
        act { profiles.applyAsProvider(form.businessName, Truck(form.truckType, form.maxWeightKg)) }
    }

    private fun postTrip() {
        val form = state.value.tripForm
        if (!form.isComplete) return
        val departure = timeOn(clock.now(), form.daysAhead, form.hour)
        if (departure <= clock.now()) {
            mutate(DriveMutation.Failed(AppError.Invalid("Pick a departure later than now")))
            return
        }
        act(onSuccess = DriveMutation.TripPosted) {
            trips.post(TripDraft(form.origin!!, form.destination!!, departure, form.maxDetourKm, form.price.toIntOrNull()))
        }
    }

    private fun act(onSuccess: DriveMutation = DriveMutation.Done, action: suspend () -> Outcome<Unit>) {
        launchOnce("action") {
            mutate(DriveMutation.Working)
            mutate(action().fold({ onSuccess }, DriveMutation::Failed))
        }
    }

    override fun reduce(state: DriveState, mutation: DriveMutation): DriveState = when (mutation) {
        is DriveMutation.ProviderLoaded -> state.copy(loading = false, provider = mutation.provider)
        is DriveMutation.TripsLoaded -> state.copy(trips = mutation.trips)
        is DriveMutation.NearbyLoaded -> state.copy(nearby = mutation.jobs)
        is DriveMutation.ApplicationEdited -> state.copy(application = mutation.application, error = null)
        is DriveMutation.TripEdited -> state.copy(tripForm = mutation.form, error = null)
        DriveMutation.Working -> state.copy(busy = true, error = null)
        DriveMutation.Done -> state.copy(busy = false)
        DriveMutation.TripPosted -> state.copy(busy = false, tripForm = TripForm())
        is DriveMutation.Failed -> state.copy(loading = false, busy = false, error = mutation.error)
    }
}
