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

    /** Has a job to do; comes back by itself when that is delivered or cancelled. */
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
        jobs.any { it.keepsBusy(me) } -> Availability.ON_JOB
        else -> Availability.AVAILABLE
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
