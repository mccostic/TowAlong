package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.Place
import com.towalong.app.model.Trip
import com.towalong.app.model.TripMatch
import com.towalong.app.model.VehicleClass

/** When the customer wants the tow; [daysAhead] null means as soon as possible. */
data class When(val daysAhead: Int? = null, val hour: Int = 9)

data class RequestForm(
    val pickup: Place? = null,
    val dropoff: Place? = null,
    val vehicleClass: VehicleClass = VehicleClass.CAR,
    val make: String = "",
    val model: String = "",
    val problem: String = "",
    val rolls: Boolean = true,
    val note: String = "",
    val time: When = When(),
) {
    val isComplete: Boolean
        get() = pickup != null && dropoff != null && pickup != dropoff &&
            make.isNotBlank() && model.isNotBlank() && problem.isNotBlank()
}

/** One list from the vehicle catalog, fetched when its picker is first opened. */
data class Choices(val items: List<String> = emptyList(), val loading: Boolean = false, val failed: Boolean = false)

data class RequestState(
    val form: RequestForm = RequestForm(),
    /** Null until a search has run for the current form. */
    val matches: List<TripMatch>? = null,
    val busy: Boolean = false,
    val searching: Boolean = false,
    val error: AppError? = null,
    /** Trucks listed right now, shown before the customer searches. */
    /** Null while loading. */
    val headingOut: List<Trip>? = null,
    val makes: Choices = Choices(),
    val models: Choices = Choices(),
)

sealed interface RequestIntent {
    data class Edit(val form: RequestForm) : RequestIntent
    data object LoadMakes : RequestIntent
    data object LoadModels : RequestIntent
    data object Search : RequestIntent
    data class Book(val match: TripMatch) : RequestIntent
    data object SendToNearby : RequestIntent
}

sealed interface RequestMutation {
    data class Edited(val form: RequestForm) : RequestMutation
    data class Makes(val choices: Choices) : RequestMutation
    data class Models(val choices: Choices) : RequestMutation
    data object Working : RequestMutation
    data object Searching : RequestMutation
    data class HeadingOutLoaded(val trips: List<Trip>) : RequestMutation
    data class Found(val matches: List<TripMatch>) : RequestMutation
    data object Sent : RequestMutation
    data class Failed(val error: AppError) : RequestMutation
}

sealed interface RequestEffect {
    data class OpenJob(val jobId: String) : RequestEffect
}
