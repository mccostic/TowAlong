package com.towalong.app.model

/** NONE until a towing company is registered; only APPROVED ones can be listed or take jobs. */
enum class ProviderStatus { NONE, PENDING, APPROVED, REJECTED }

data class ProviderDetails(
    val businessName: String,
    val truck: Truck,
    val status: ProviderStatus,
    val documents: Set<DocumentKind> = emptySet(),
    /** Set while the provider is taking "nearby now" jobs. */
    val availableAt: Place? = null,
    val availableRadiusKm: Int = 50,
)

enum class DocumentKind { DRIVER_LICENCE, VEHICLE_REGISTRATION, INSURANCE }

/** An account is a customer until it registers a towing company, which fills in [provider]. */
data class Profile(
    val userId: String,
    val name: String,
    val phone: String,
    val provider: ProviderDetails? = null,
) {
    val providerStatus: ProviderStatus get() = provider?.status ?: ProviderStatus.NONE
    val isCompany: Boolean get() = provider != null
    val isComplete: Boolean get() = name.isNotBlank() && phone.isNotBlank()
}
