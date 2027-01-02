package com.towalong.app.model

import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** A truck heading somewhere with room for a tow. A provider has at most one at a time. */
data class Trip(
    val id: String,
    val providerId: String,
    val providerName: String,
    val origin: Place,
    val destination: Place,
    val route: List<LatLng>,
    val departure: Instant,
    val truck: Truck,
    val maxDetourKm: Int,
    /** The provider's own asking price; the app does not price jobs. */
    val priceCad: Int?,
    /** What customers have made of the company so far. */
    val rating: Rating = Rating(),
) {
    /** When the listing comes down by itself. */
    val expiresAt: Instant get() = departure + LISTING_TIME

    companion object {
        /** As long as a listing lasts. The server holds the same number, in `firebase/functions/expire.js`. */
        val LISTING_TIME = 1.hours
    }
}

/** What one truck would tow a job for. The customer picks among them. */
data class Quote(val providerId: String, val company: String, val priceCad: Int, val note: String, val createdAt: Instant) {
    companion object {
        /** firebase/firestore.rules has the same limits. */
        val PRICE_CAD = 1..100_000
        const val MAX_NOTE = 500
    }
}

/** "I'm here, heading there." The truck is taken to be leaving now. */
data class TripDraft(val origin: Place, val destination: Place, val priceCad: Int?)

data class TowRequest(
    val pickup: Place,
    val dropoff: Place,
    val vehicle: Vehicle,
    val note: String = "",
    /** Null means "as soon as possible". */
    val scheduledFor: Instant? = null,
    /** Any further vehicles going on the same trip. */
    val moreVehicles: List<Vehicle> = emptyList(),
    /** The id of the expired request this one asks again for. */
    val repeatOf: String? = null,
) {
    val vehicles: List<Vehicle> get() = listOf(vehicle) + moreVehicles

    companion object {
        const val MAX_VEHICLES = 4

        /** For each vehicle. */
        const val MAX_PHOTOS = 4
        const val MAX_NOTE = 1000
    }
}

enum class JobStatus {
    OPEN,

    /** The truck the customer booked turned it down; it waits for the customer to say what next. */
    DECLINED,
    ACCEPTED,

    /** On the way to the pick-up. */
    EN_ROUTE,

    /** At the pick-up, before the vehicle is on the truck. */
    AT_PICKUP,
    LOADED,

    /** Loaded and on the way to the drop-off. */
    IN_TRANSIT,

    /** At the drop-off, where the delivery picture is taken. */
    ARRIVED,
    DELIVERED,
    CANCELLED,

    /** Nobody took it in time. It follows from the times, see [Job.asOf], and is stored only once asked for again. */
    EXPIRED,

    ;

    val isFinished: Boolean get() = this == DELIVERED || this == CANCELLED || this == EXPIRED

    /** The step the assigned provider takes next, if any. */
    val next: JobStatus?
        get() = when (this) {
            ACCEPTED -> EN_ROUTE
            EN_ROUTE -> AT_PICKUP
            AT_PICKUP -> LOADED
            LOADED -> IN_TRANSIT
            IN_TRANSIT -> ARRIVED
            ARRIVED -> DELIVERED
            OPEN, DECLINED, DELIVERED, CANCELLED, EXPIRED -> null
        }

    /** No truck has it yet, so it can still run out of time. */
    val isUnclaimed: Boolean get() = this == OPEN || this == DECLINED

    /** Once the vehicle is on the truck it has to be delivered. */
    val customerCanCancel: Boolean get() = this == OPEN || this == DECLINED || this == ACCEPTED || this == EN_ROUTE || this == AT_PICKUP

    /** While the truck is out on the job, its position is shared and shown on a map. */
    val isTracked: Boolean get() = this == EN_ROUTE || this == AT_PICKUP || this == LOADED || this == IN_TRANSIT || this == ARRIVED

    /** The truck gets the customer's number only once the customer can no longer call the job off. */
    val sharesCustomerPhone: Boolean get() = this == LOADED || this == IN_TRANSIT || this == ARRIVED || this == DELIVERED
}

private val LATE_ACCEPTANCE = 1.hours
private val ASAP_LIFETIME = 24.hours

data class Job(
    val id: String,
    val customerId: String,
    val request: TowRequest,
    val status: JobStatus,
    val createdAt: Instant,
    val providerId: String? = null,
    /** Set when the customer booked one truck; only that provider sees the job until they decline. */
    val offeredTo: String? = null,
    val tripId: String? = null,
    /** The booked provider who turned it down, and so is never offered it again. */
    val declinedBy: String? = null,
    /** The other party, as visible to the signed-in user. Null until a truck accepts. */
    val contactName: String? = null,
    val contactPhone: String? = null,
    val rating: Int? = null,
    /** Where the customer's pictures are stored: one list for each of [TowRequest.vehicles], in that order. */
    val photos: List<List<String>> = emptyList(),
    /** The driver's picture of the vehicle where they left it; there once it is delivered. */
    val deliveryPhoto: String? = null,
    /** What the customer agreed to pay, from the quote they took. */
    val priceCad: Int? = null,
    /** With this vehicle on board, the truck is going to pick up another. Set by a function. */
    val driverStopping: Boolean = false,
) {
    /**
     * Until when a truck may take it: a while past the time asked for, or a day after asking for one as soon as
     * possible. firebase/firestore.rules has the same limits.
     */
    val expiresAt: Instant
        get() = request.scheduledFor?.plus(LATE_ACCEPTANCE) ?: (createdAt + ASAP_LIFETIME)

    /** The job as it stands at [now]: one still waiting for a truck past its time has expired. */
    fun asOf(now: Instant): Job = if (status.isUnclaimed && now >= expiresAt) copy(status = JobStatus.EXPIRED) else this

    /** Whether [provider] has taken this job and it is neither delivered nor cancelled. */
    fun keepsBusy(provider: String): Boolean = providerId == provider && !status.isUnclaimed && !status.isFinished

    /** Whether the vehicles are on the truck and it is still driving them. */
    val isAboard: Boolean get() = status == JobStatus.LOADED || status == JobStatus.IN_TRANSIT

    fun isCarriedBy(provider: String): Boolean = providerId == provider && isAboard

    /** Whether the customer can give up on the one truck booked and offer this to all of them. */
    val canGoToAnyTruck: Boolean get() = status == JobStatus.DECLINED || (status == JobStatus.OPEN && offeredTo != null)

    fun photosOf(vehicle: Int): List<String> = photos.getOrElse(vehicle) { emptyList() }

    companion object {
        /** The name a picture is stored under. The first vehicle's are numbered alone. */
        fun photoName(vehicle: Int, index: Int): String = if (vehicle == 0) "$index" else "$vehicle-$index"
    }
}
