package com.towalong.app.maps

import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

data class PlaceState(
    val query: String = "",
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val locating: Boolean = false,
    val searching: Boolean = false,
    val error: AppError? = null,
)

sealed interface PlaceIntent {
    data class Typed(val query: String) : PlaceIntent
    data class Pick(val suggestion: PlaceSuggestion) : PlaceIntent
    data object UseCurrentLocation : PlaceIntent
    data class PickedOnMap(val location: LatLng) : PlaceIntent
}

sealed interface PlaceMutation {
    data class Query(val value: String) : PlaceMutation
    data class Suggested(val suggestions: List<PlaceSuggestion>) : PlaceMutation
    data object Locating : PlaceMutation
    data object Done : PlaceMutation
    data class Failed(val error: AppError) : PlaceMutation
}

sealed interface PlaceEffect {
    data class Chosen(val place: Place) : PlaceEffect
}

/** One address box. */
class PlaceViewModel(private val search: PlaceSearch, private val location: DeviceLocation) :
    MviViewModel<PlaceIntent, PlaceMutation, PlaceState, PlaceEffect>(PlaceState()) {

    override fun handle(intent: PlaceIntent) {
        when (intent) {
            is PlaceIntent.Typed -> {
                mutate(PlaceMutation.Query(intent.query))
                launchLatest("search") {
                    if (intent.query.trim().length < MIN_QUERY) return@launchLatest
                    // Wait for a pause in typing: each request is one the maps account counts.
                    delay(PAUSE)
                    mutate(search.suggest(intent.query).fold(PlaceMutation::Suggested, PlaceMutation::Failed))
                }
            }
            is PlaceIntent.Pick -> launchLatest("choose") { choose(search.resolve(intent.suggestion)) }
            is PlaceIntent.PickedOnMap -> launchLatest("choose") { choose(search.placeAt(intent.location)) }
            PlaceIntent.UseCurrentLocation -> launchLatest("choose") {
                mutate(PlaceMutation.Locating)
                when (val here = location.current()) {
                    is Outcome.Success -> choose(search.placeAt(here.value))
                    is Outcome.Failure -> mutate(PlaceMutation.Failed(here.error))
                }
            }
        }
    }

    private fun choose(found: Outcome<Place>) {
        when (found) {
            is Outcome.Success -> {
                mutate(PlaceMutation.Done)
                emit(PlaceEffect.Chosen(found.value))
            }
            is Outcome.Failure -> mutate(PlaceMutation.Failed(found.error))
        }
    }

    override fun reduce(state: PlaceState, mutation: PlaceMutation): PlaceState = when (mutation) {
        is PlaceMutation.Query -> state.copy(
            query = mutation.value,
            suggestions = if (mutation.value.trim().length < MIN_QUERY) emptyList() else state.suggestions,
            searching = mutation.value.trim().length >= MIN_QUERY,
            error = null,
        )
        is PlaceMutation.Suggested -> state.copy(suggestions = mutation.suggestions, searching = false)
        PlaceMutation.Locating -> state.copy(locating = true, error = null)
        PlaceMutation.Done -> PlaceState()
        is PlaceMutation.Failed -> state.copy(locating = false, searching = false, error = mutation.error)
    }

    private companion object {
        const val MIN_QUERY = 3
        val PAUSE = 300.milliseconds
    }
}
