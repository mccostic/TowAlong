package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Place
import com.towalong.app.model.Trip
import com.towalong.app.model.TripMatch
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import kotlin.time.Instant

/** The request is filled in a step at a time, and checked over before it goes. */
enum class RequestStep(val title: String) {
    ROUTE("Pick-up and drop-off"),
    VEHICLE("Vehicle details"),
    CONDITION("When and condition"),
    EXTRAS("Photos and notes"),
    SUMMARY("Summary"),
}

data class RequestForm(
    val pickup: Place? = null,
    val dropoff: Place? = null,
    val vehicleClass: VehicleClass = VehicleClass.CAR,
    val make: String = "",
    val model: String = "",
    val year: Int? = null,
    val status: VehicleStatus? = null,
    val problem: String = "",
    val note: String = "",
    val photos: List<DocumentFile> = emptyList(),
    /** Null means as soon as possible. */
    val scheduledFor: Instant? = null,
) {
    val hasRoute: Boolean get() = pickup != null && dropoff != null && pickup != dropoff

    val hasVehicle: Boolean get() = make.isNotBlank() && model.isNotBlank() && year != null

    /** A vehicle that runs may simply need moving, so only the others have to say what is wrong. */
    val hasCondition: Boolean get() = status != null && (status == VehicleStatus.RUNS || problem.isNotBlank())

    val isComplete: Boolean get() = hasRoute && hasVehicle && hasCondition
}

/** One list from the vehicle catalog, fetched when its picker is first opened. */
data class Choices(val items: List<String> = emptyList(), val loading: Boolean = false, val failed: Boolean = false)

data class RequestState(
    val form: RequestForm = RequestForm(),
    val step: RequestStep = RequestStep.ROUTE,
    /** For the make, model and year in [form]; null if there are none published, or while they load. */
    val specs: VehicleSpecs? = null,
    val specsLoading: Boolean = false,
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
    data object Next : RequestIntent
    data object Back : RequestIntent
    data class GoTo(val step: RequestStep) : RequestIntent
    data class AddPhotos(val photos: List<DocumentFile>) : RequestIntent
    data class RemovePhoto(val index: Int) : RequestIntent
    data object LoadMakes : RequestIntent
    data object LoadModels : RequestIntent
    data object Search : RequestIntent
    data class Book(val match: TripMatch) : RequestIntent
    data object SendToNearby : RequestIntent
}

sealed interface RequestMutation {
    data class Edited(val form: RequestForm) : RequestMutation
    data class Stepped(val step: RequestStep) : RequestMutation
    data object SpecsLoading : RequestMutation
    data class Specs(val specs: VehicleSpecs?) : RequestMutation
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
