package com.towalong.app.feature.drive

import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.Place
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.Trip
import com.towalong.app.model.TruckType

data class Application(
    val businessName: String = "",
    val truckType: TruckType = TruckType.FLATBED,
    val maxWeightKg: Int = 3500,
)

data class TripForm(
    val origin: Place? = null,
    val destination: Place? = null,
    val daysAhead: Int = 0,
    val hour: Int = 17,
    val maxDetourKm: Int = 15,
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
    val trips: List<Trip> = emptyList(),
    val nearby: List<Job> = emptyList(),
    val busy: Boolean = false,
    val error: AppError? = null,
)

sealed interface DriveIntent {
    data class EditApplication(val application: Application) : DriveIntent
    data object Apply : DriveIntent
    data class Upload(val kind: DocumentKind, val fileName: String, val bytes: ByteArray) : DriveIntent
    /** A null town goes off duty. */
    data class SetAvailability(val at: Place?, val radiusKm: Int) : DriveIntent
    data class EditTrip(val form: TripForm) : DriveIntent
    data object PostTrip : DriveIntent
    data class WithdrawTrip(val tripId: String) : DriveIntent
}

sealed interface DriveMutation {
    data class ProviderLoaded(val provider: ProviderDetails?) : DriveMutation
    data class TripsLoaded(val trips: List<Trip>) : DriveMutation
    data class NearbyLoaded(val jobs: List<Job>) : DriveMutation
    data class ApplicationEdited(val application: Application) : DriveMutation
    data class TripEdited(val form: TripForm) : DriveMutation
    data object Working : DriveMutation
    data object Done : DriveMutation
    data object TripPosted : DriveMutation
    data class Failed(val error: AppError) : DriveMutation
}
