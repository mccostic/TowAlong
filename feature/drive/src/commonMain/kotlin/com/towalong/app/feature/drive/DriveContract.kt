package com.towalong.app.feature.drive

import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Place
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.Trip
import com.towalong.app.model.TruckType

/** From a light trailer to a heavy wrecker; outside this it is taken for a typing slip. */
val TRUCK_WEIGHT_KG = 500..40_000

data class Application(
    val businessName: String = "",
    val truckType: TruckType = TruckType.FLATBED,
    val maxWeightKg: Int = 3500,
    val documents: Map<DocumentKind, DocumentFile> = emptyMap(),
) {
    val isComplete: Boolean
        get() = businessName.isNotBlank() && maxWeightKg in TRUCK_WEIGHT_KG && documents.keys.containsAll(DocumentKind.entries)
}

data class TripForm(
    val origin: Place? = null,
    val destination: Place? = null,
    val price: String = "",
) {
    val isComplete: Boolean get() = origin != null && destination != null && origin != destination
}

data class DriveState(
    val loading: Boolean = true,
    /** Null until the account has applied. */
    val provider: ProviderDetails? = null,
    val application: Application = Application(),
    val tripForm: TripForm = TripForm(),
    /** Null while loading. */
    val trips: List<Trip>? = null,
    val busy: Boolean = false,
    val error: AppError? = null,
)

sealed interface DriveIntent {
    data class EditApplication(val application: Application) : DriveIntent
    data object Apply : DriveIntent
    data class Attach(val kind: DocumentKind, val file: DocumentFile) : DriveIntent
    data class EditTrip(val form: TripForm) : DriveIntent
    data object PostTrip : DriveIntent
    data class WithdrawTrip(val tripId: String) : DriveIntent
}

sealed interface DriveMutation {
    data class ProviderLoaded(val provider: ProviderDetails?) : DriveMutation
    data class TripsLoaded(val trips: List<Trip>) : DriveMutation
    data class ApplicationEdited(val application: Application) : DriveMutation
    data class TripEdited(val form: TripForm) : DriveMutation
    data object Working : DriveMutation
    data object Done : DriveMutation
    data object TripPosted : DriveMutation
    data class Failed(val error: AppError) : DriveMutation
}
