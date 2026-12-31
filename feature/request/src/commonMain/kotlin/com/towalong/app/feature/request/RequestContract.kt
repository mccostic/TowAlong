package com.towalong.app.feature.request

import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Place
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import kotlin.time.Instant
import org.jetbrains.compose.resources.StringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** A vehicle already described, with its own pictures. */
data class AddedVehicle(val vehicle: Vehicle, val photos: List<DocumentFile> = emptyList())

/** The request is filled in a step at a time, and checked over before it goes. */
enum class RequestStep(val title: StringResource) {
    ROUTE(Res.string.step_route),
    VEHICLE(Res.string.step_vehicle),
    CONDITION(Res.string.step_condition),
    EXTRAS(Res.string.step_note),
    SUMMARY(Res.string.step_summary),
}

data class RequestForm(
    val pickup: Place? = null,
    val dropoff: Place? = null,
    /** Vehicles already described. The fields below are the one being filled in, which is the last. */
    val added: List<AddedVehicle> = emptyList(),
    val vehicleClass: VehicleClass = VehicleClass.CAR,
    val make: String = "",
    val model: String = "",
    val year: Int? = null,
    val status: VehicleStatus? = null,
    val problem: String = "",
    val note: String = "",
    /** Of the vehicle in the fields. */
    val photos: List<DocumentFile> = emptyList(),
    /** Null means as soon as possible. */
    val scheduledFor: Instant? = null,
    /** The expired job being asked again. */
    val repeatOf: String? = null,
) {
    val hasRoute: Boolean get() = pickup != null && dropoff != null && pickup != dropoff

    val hasVehicle: Boolean get() = make.isNotBlank() && model.isNotBlank() && year != null

    /** Saying what is wrong helps, but the condition is what decides the truck. */
    val hasCondition: Boolean get() = status != null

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
    val makes: Choices = Choices(),
    val models: Choices = Choices(),
)

sealed interface RequestIntent {
    data class Edit(val form: RequestForm) : RequestIntent
    data object Next : RequestIntent
    data object DismissError : RequestIntent

    /** Keeps the vehicle just described and starts on another. */
    data object AddVehicle : RequestIntent

    /** Vehicles are numbered as they are listed: those in [RequestForm.added], then the one in the fields. */
    data class EditVehicle(val index: Int) : RequestIntent
    data class RemoveVehicle(val index: Int) : RequestIntent
    data object Back : RequestIntent
    data class GoTo(val step: RequestStep) : RequestIntent
    data class AddPhotos(val photos: List<DocumentFile>) : RequestIntent
    data class RemovePhoto(val index: Int) : RequestIntent
    data object LoadMakes : RequestIntent
    data object LoadModels : RequestIntent
    data object Search : RequestIntent
    data class Book(val match: TripMatch) : RequestIntent
    data object SendToNearby : RequestIntent

    /** Fills the form from an earlier job, to be asked for again at a new time. */
    data class Repeat(val jobId: String) : RequestIntent
}

sealed interface RequestMutation {
    data class Edited(val form: RequestForm) : RequestMutation

    /** Another vehicle is now in the fields, taken whole. */
    data class Switched(val form: RequestForm) : RequestMutation
    data class Stepped(val step: RequestStep) : RequestMutation
    data object SpecsLoading : RequestMutation
    data class Specs(val specs: VehicleSpecs?) : RequestMutation
    data class Makes(val choices: Choices) : RequestMutation
    data class Models(val choices: Choices) : RequestMutation
    data object Working : RequestMutation
    data object ErrorSeen : RequestMutation
    data object Searching : RequestMutation
    data class Found(val matches: List<TripMatch>) : RequestMutation
    data object Sent : RequestMutation
    data class Failed(val error: AppError) : RequestMutation
}

sealed interface RequestEffect {
    data class OpenJob(val jobId: String) : RequestEffect
}
