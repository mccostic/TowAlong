package com.towalong.app.feature.drive

import com.towalong.app.model.AppError
import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.Place
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.Trip
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType

data class Application(
    val businessName: String = "",
    val truckType: TruckType = TruckType.FLATBED,
    val maxWeightKg: Int = 3500,
    val documents: Map<DocumentKind, DocumentFile> = emptyMap(),
) {
    val isComplete: Boolean
        get() = businessName.isNotBlank() && maxWeightKg in Truck.WEIGHT_KG && documents.keys.containsAll(DocumentKind.entries)
}

data class TripForm(val origin: Place? = null, val destination: Place? = null, val price: String = "") {
    val isComplete: Boolean get() = origin != null && destination != null && origin != destination
}

data class DriveState(
    val loading: Boolean = true,
    /** Null until the account has applied. */
    val provider: ProviderDetails? = null,
    val application: Application = Application(),
    val tripForm: TripForm = TripForm(),
    val userId: String = "",
    /** The company's jobs, which say whether it is on one. */
    val jobs: List<Job> = emptyList(),
    /** Null while loading. */
    val trips: List<Trip>? = null,
    val busy: Boolean = false,
    val error: AppError? = null,
) {
    /** A truck with any job isn't listed, even one with room to quote for more on its way. */
    val availability: Availability
        get() {
            val found = provider?.availability(userId, jobs) ?: Availability.AVAILABLE
            return if (found == Availability.AVAILABLE && jobs.any { it.keepsBusy(userId) }) Availability.ON_JOB else found
        }
}

sealed interface DriveIntent {
    data class EditApplication(val application: Application) : DriveIntent
    data object Apply : DriveIntent
    data class Attach(val kind: DocumentKind, val file: DocumentFile) : DriveIntent
    data class EditTrip(val form: TripForm) : DriveIntent
    data object PostTrip : DriveIntent
    data class WithdrawTrip(val tripId: String) : DriveIntent
}

sealed interface DriveMutation {
    data class ProviderLoaded(val provider: ProviderDetails?, val userId: String = "") : DriveMutation
    data class JobsLoaded(val jobs: List<Job>) : DriveMutation
    data class TripsLoaded(val trips: List<Trip>) : DriveMutation
    data class ApplicationEdited(val application: Application) : DriveMutation
    data class TripEdited(val form: TripForm) : DriveMutation
    data object Working : DriveMutation
    data object Done : DriveMutation
    data object TripPosted : DriveMutation
    data class Failed(val error: AppError) : DriveMutation
}
