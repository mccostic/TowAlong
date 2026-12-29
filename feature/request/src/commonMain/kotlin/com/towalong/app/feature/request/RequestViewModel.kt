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
) : MviViewModel<RequestIntent, RequestMutation, RequestState, RequestEffect>(RequestState()) {

    init {
        launch {
            trips.observeHeadingOut().collect {
                mutate(it.fold(RequestMutation::HeadingOutLoaded, RequestMutation::Failed))
            }
        }
    }

    override fun handle(intent: RequestIntent) {
        when (intent) {
            is RequestIntent.Edit -> mutate(RequestMutation.Edited(intent.form))
            RequestIntent.Search -> search()
            is RequestIntent.Book -> send(intent.match)
            RequestIntent.SendToNearby -> send(match = null)
        }
    }

    private fun search() {
        val request = validRequest() ?: return
        launchLatest("search") {
            mutate(RequestMutation.Working)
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
            vehicle = Vehicle(description.trim(), vehicleClass, vehicleClass.typicalWeightKg, rolls),
            note = note.trim(),
            scheduledFor = time.daysAhead?.let { timeOn(clock.now(), it, time.hour) },
        )
    }

    override fun reduce(state: RequestState, mutation: RequestMutation): RequestState = when (mutation) {
        is RequestMutation.Edited -> RequestState(headingOut = state.headingOut, form = mutation.form)
        is RequestMutation.HeadingOutLoaded -> state.copy(headingOut = mutation.trips)
        RequestMutation.Working -> state.copy(busy = true, error = null)
        is RequestMutation.Found -> state.copy(busy = false, matches = mutation.matches)
        RequestMutation.Sent -> RequestState(headingOut = state.headingOut)
        is RequestMutation.Failed -> state.copy(busy = false, error = mutation.error)
    }
}
