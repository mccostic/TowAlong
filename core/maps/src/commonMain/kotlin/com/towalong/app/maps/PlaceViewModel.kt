package com.towalong.app.maps

import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.PlaceSuggestion
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.fold
import com.towalong.app.model.hasPostcode
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

data class PlaceState(
    val query: String = "",
    val suggestions: List<PlaceSuggestion> = emptyList(),
    val locating: Boolean = false,
    val searching: Boolean = false,
    val error: AppError? = null,
    /** Where the phone is, if it may be asked: nearer addresses come first. */
    val near: LatLng? = null,
    /** The address under the map's pin. */
    val pin: Place? = null,
    val pinSearching: Boolean = false,
    /** Only an address with a whole postal code may be chosen. */
    val needsPostcode: Boolean = false,
    /** What was just chosen had none. */
    val noPostcode: Boolean = false,
)

sealed interface PlaceIntent {
    data class Typed(val query: String) : PlaceIntent
    data class Pick(val suggestion: PlaceSuggestion) : PlaceIntent
    data object UseCurrentLocation : PlaceIntent
    data class PickedOnMap(val location: LatLng) : PlaceIntent
    data class MapMoved(val center: LatLng) : PlaceIntent

    /** The search screen has been opened. */
    data class Opened(val needsPostcode: Boolean = false) : PlaceIntent

    /** Start over, for another field or because the screen is closing. */
    data object Reset : PlaceIntent
}

sealed interface PlaceMutation {
    data class Query(val value: String) : PlaceMutation
    data class Suggested(val suggestions: List<PlaceSuggestion>) : PlaceMutation
    data object Locating : PlaceMutation
    data object Done : PlaceMutation
    data class Failed(val error: AppError) : PlaceMutation
    data class Near(val location: LatLng) : PlaceMutation
    data class Asked(val needsPostcode: Boolean) : PlaceMutation
    data object NoPostcode : PlaceMutation
    data object PinMoved : PlaceMutation
    data class Pinned(val place: Place?) : PlaceMutation
}

sealed interface PlaceEffect {
    data class Chosen(val place: Place) : PlaceEffect
}

/** Finding one place. */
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
                    mutate(search.suggest(intent.query, state.value.near).fold(PlaceMutation::Suggested, PlaceMutation::Failed))
                }
            }

            is PlaceIntent.Pick -> launchLatest("choose") { choose(search.resolve(intent.suggestion)) }

            // The address already on screen is the one they agreed to.
            is PlaceIntent.PickedOnMap -> launchLatest("choose") {
                val shown = state.value.pin?.takeIf { it.location == intent.location }
                choose(if (shown != null) Outcome.Success(shown) else search.placeAt(intent.location))
            }

            is PlaceIntent.MapMoved -> launchLatest("pin") {
                mutate(PlaceMutation.PinMoved)
                // Wait for the map to come to rest.
                delay(PAUSE)
                // The pin keeps the exact spot, whatever point the address belongs to.
                val found = search.placeAt(intent.center)
                mutate(PlaceMutation.Pinned((found as? Outcome.Success)?.value?.copy(location = intent.center)))
            }

            is PlaceIntent.Opened -> launchLatest("near") {
                mutate(PlaceMutation.Asked(intent.needsPostcode))
                // Only a help to searching, so not knowing is not an error.
                val here = location.current()
                if (here is Outcome.Success) mutate(PlaceMutation.Near(here.value))
            }

            PlaceIntent.Reset -> {
                for (key in listOf("search", "choose", "pin")) launchLatest(key) {}
                mutate(PlaceMutation.Done)
            }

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
            is Outcome.Success -> if (state.value.needsPostcode && search.knowsPostcodes && !found.value.hasPostcode) {
                mutate(PlaceMutation.NoPostcode)
            } else {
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
            noPostcode = false,
        )

        is PlaceMutation.Suggested -> state.copy(suggestions = mutation.suggestions, searching = false)

        PlaceMutation.Locating -> state.copy(locating = true, error = null, noPostcode = false)

        PlaceMutation.Done -> PlaceState(near = state.near, needsPostcode = state.needsPostcode)

        is PlaceMutation.Failed -> state.copy(locating = false, searching = false, error = mutation.error)

        is PlaceMutation.Near -> state.copy(near = mutation.location)

        is PlaceMutation.Asked -> state.copy(needsPostcode = mutation.needsPostcode)

        PlaceMutation.NoPostcode -> state.copy(locating = false, searching = false, noPostcode = true)

        PlaceMutation.PinMoved -> state.copy(pin = null, pinSearching = true, error = null)

        is PlaceMutation.Pinned -> state.copy(pin = mutation.place, pinSearching = false)
    }

    private companion object {
        const val MIN_QUERY = 3
        val PAUSE = 300.milliseconds
    }
}
