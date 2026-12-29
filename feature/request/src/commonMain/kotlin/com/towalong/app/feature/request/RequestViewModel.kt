package com.towalong.app.feature.request

import com.towalong.app.data.JobRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.designsystem.timeOn
import com.towalong.app.designsystem.typicalWeightKg
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock

class RequestViewModel(
    private val trips: TripRepository,
    private val jobs: JobRepository,
    private val clock: Clock,
    private val catalog: VehicleCatalog,
) : MviViewModel<RequestIntent, RequestMutation, RequestState, RequestEffect>(RequestState()) {

    init {
        launch {
            trips.observeHeadingOut().collect {
                // A failed list is shown as empty, with the error, rather than loading for ever.
                if (it is Outcome.Failure) mutate(RequestMutation.HeadingOutLoaded(emptyList()))
                mutate(it.fold(RequestMutation::HeadingOutLoaded, RequestMutation::Failed))
            }
        }
    }

    override fun handle(intent: RequestIntent) {
        when (intent) {
            is RequestIntent.Edit -> mutate(RequestMutation.Edited(intent.form))
            RequestIntent.LoadMakes -> loadMakes()
            RequestIntent.LoadModels -> loadModels()
            RequestIntent.Search -> search()
            is RequestIntent.Book -> send(intent.match)
            RequestIntent.SendToNearby -> send(match = null)
        }
    }

    private fun loadMakes() {
        if (state.value.makes.items.isNotEmpty() || state.value.makes.loading) return
        val vehicleClass = state.value.form.vehicleClass
        launchLatest("makes") {
            mutate(RequestMutation.Makes(Choices(loading = true)))
            val choices = catalog.makes(vehicleClass).toChoices()
            if (vehicleClass == state.value.form.vehicleClass) mutate(RequestMutation.Makes(choices))
        }
    }

    private fun loadModels() {
        if (state.value.models.items.isNotEmpty() || state.value.models.loading) return
        val (vehicleClass, make) = state.value.form.let { it.vehicleClass to it.make }
        if (make.isBlank()) return
        launchLatest("models") {
            mutate(RequestMutation.Models(Choices(loading = true)))
            val choices = catalog.models(make, vehicleClass).toChoices()
            val form = state.value.form
            if (vehicleClass == form.vehicleClass && make == form.make) mutate(RequestMutation.Models(choices))
        }
    }

    private fun Outcome<List<String>>.toChoices() = fold({ Choices(items = it) }, { Choices(failed = true) })

    private fun search() {
        val request = validRequest() ?: return
        launchLatest("search") {
            mutate(RequestMutation.Searching)
            val form = state.value.form
            val outcome = trips.findMatches(request)
            // The form may have been edited while we waited; stale results would be booked against it.
            if (form == state.value.form) {
                mutate(outcome.fold(RequestMutation::Found, RequestMutation::Failed))
            }
        }
    }

    private fun send(match: TripMatch?) {
        val request = validRequest() ?: return
        launchOnce("send") {
            mutate(RequestMutation.Working)
            when (val outcome = jobs.request(request, match)) {
                is Outcome.Success -> {
                    mutate(RequestMutation.Sent)
                    emit(RequestEffect.OpenJob(outcome.value.id))
                }
                is Outcome.Failure -> mutate(RequestMutation.Failed(outcome.error))
            }
        }
    }

    private fun validRequest(): TowRequest? {
        val request = state.value.form.toRequest() ?: return null
        val wanted = request.scheduledFor
        if (wanted != null && wanted <= clock.now()) {
            mutate(RequestMutation.Failed(AppError.Invalid("Pick a time later than now")))
            return null
        }
        return request
    }

    private fun RequestForm.toRequest(): TowRequest? {
        if (!isComplete) return null
        return TowRequest(
            pickup = pickup!!,
            dropoff = dropoff!!,
            vehicle = Vehicle(make.trim(), model.trim(), problem.trim(), vehicleClass, vehicleClass.typicalWeightKg, rolls),
            note = note.trim(),
            scheduledFor = time.daysAhead?.let { timeOn(clock.now(), it, time.hour) },
        )
    }

    override fun reduce(state: RequestState, mutation: RequestMutation): RequestState = when (mutation) {
        is RequestMutation.Edited -> edited(state, mutation.form)
        is RequestMutation.HeadingOutLoaded -> state.copy(headingOut = mutation.trips)
        is RequestMutation.Makes -> state.copy(makes = mutation.choices)
        is RequestMutation.Models -> state.copy(models = mutation.choices)
        RequestMutation.Working -> state.copy(busy = true, error = null)
        RequestMutation.Searching -> state.copy(busy = true, searching = true, error = null)
        is RequestMutation.Found -> state.copy(busy = false, searching = false, matches = mutation.matches)
        RequestMutation.Sent -> RequestState(headingOut = state.headingOut)
        is RequestMutation.Failed -> state.copy(busy = false, searching = false, error = mutation.error)
    }

    /** A make belongs to a kind of vehicle and a model to a make, so changing one clears what hangs off it. */
    private fun edited(state: RequestState, changed: RequestForm): RequestState {
        val newClass = changed.vehicleClass != state.form.vehicleClass
        val newMake = newClass || changed.make != state.form.make
        // Only what was left over is cleared, not a value that arrived with this same change.
        val form = changed.copy(
            make = if (newClass && changed.make == state.form.make) "" else changed.make,
            model = if (newMake && changed.model == state.form.model) "" else changed.model,
        )
        return RequestState(
            form = form,
            headingOut = state.headingOut,
            makes = if (newClass) Choices() else state.makes,
            models = if (newMake) Choices() else state.models,
        )
    }
}
