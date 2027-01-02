package com.towalong.app.model

/**
 * NONE until a towing company is registered; only APPROVED ones can be listed or take jobs. A SUSPENDED one
 * cannot use the app at all.
 */
enum class ProviderStatus { NONE, PENDING, APPROVED, REJECTED, SUSPENDED }

/** Whether a truck can be given work right now. */
enum class Availability {
    /** Can be listed, booked and offered jobs nearby. */
    AVAILABLE,

    /**
     * Has a job and a truck that carries a single vehicle. A flatbed with a job can take more while they fit.
     * Comes back by itself.
     */
    ON_JOB,

    /** Switched off by the company. */
    NOT_AVAILABLE,
}

data class ProviderDetails(
    val businessName: String,
    val truck: Truck,
    val status: ProviderStatus,
    val documents: Set<DocumentKind> = emptySet(),
    /** Set while the provider is taking "nearby now" jobs. */
    val availableAt: Place? = null,
    val availableRadiusKm: Int = DEFAULT_RADIUS_KM,
    /** False once the company has said it is not available. */
    val takingWork: Boolean = true,
) {
    companion object {
        const val DEFAULT_RADIUS_KM = 50
    }

    /** [jobs] are any that may be this company's; [me] is its id. */
    fun availability(me: String, jobs: List<Job>): Availability = when {
        !takingWork -> Availability.NOT_AVAILABLE
        truck.type != TruckType.FLATBED && jobs.any { it.keepsBusy(me) } -> Availability.ON_JOB
        else -> Availability.AVAILABLE
    }

    /** Whether there is room for [job] as well as what is already taken on, on board or still to be picked up. */
    fun canTake(job: Job, me: String, jobs: List<Job>): Boolean = availability(me, jobs) == Availability.AVAILABLE &&
        truck.canCarry(jobs.filter { it.keepsBusy(me) }.flatMap { it.request.vehicles } + job.request.vehicles)

    /**
     * Whether the open [job] is one to offer: one there is room for, picked up near the way a job in hand goes
     * or, with nothing on board, around where the company said it is.
     */
    fun isOffered(job: Job, me: String, jobs: List<Job>): Boolean {
        if (!canTake(job, me, jobs)) return false
        val pickup = job.request.pickup.location
        val inHand = jobs.filter { it.keepsBusy(me) }
        // As the crow flies from pick-up to drop-off: near enough to say what is worth offering.
        val onTheWay = inHand.any {
            listOf(it.request.pickup.location, it.request.dropoff.location).project(pickup).offRouteKm <= availableRadiusKm
        }
        if (inHand.any { it.isCarriedBy(me) }) return onTheWay
        return onTheWay || availableAt?.let { pickup.distanceKmTo(it.location) <= availableRadiusKm } == true
    }

    /** Nothing to review yet, or turned down: the company has to send its application (again). */
    val mustApply: Boolean
        get() = status == ProviderStatus.REJECTED ||
            (status in listOf(ProviderStatus.NONE, ProviderStatus.PENDING) && !documents.containsAll(DocumentKind.entries))
}

enum class DocumentKind { DRIVER_LICENCE, VEHICLE_REGISTRATION, INSURANCE }

/** Chosen once, when the account is set up. */
enum class Role { CUSTOMER, TOWING_COMPANY }

/** [role] is null until the account is set up; [provider] is filled in once a company registers. */
data class Profile(
    val userId: String,
    val name: String,
    val phone: String,
    val role: Role? = null,
    val provider: ProviderDetails? = null,
) {
    val providerStatus: ProviderStatus get() = provider?.status ?: ProviderStatus.NONE
    val isCompany: Boolean get() = role == Role.TOWING_COMPANY
    val isSuspended: Boolean get() = providerStatus == ProviderStatus.SUSPENDED
    val isComplete: Boolean get() = name.isNotBlank() && phone.isNotBlank() && role != null
}
