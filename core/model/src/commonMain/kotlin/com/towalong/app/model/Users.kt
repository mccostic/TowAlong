package com.towalong.app.model

/** NONE until someone taps "Offer towing"; only APPROVED providers can post trips or take jobs. */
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

/** Every account is a customer; [provider] is filled in once they offer towing. */
data class Profile(
    val userId: String,
    val name: String,
    val phone: String,
    val provider: ProviderDetails? = null,
) {
    val providerStatus: ProviderStatus get() = provider?.status ?: ProviderStatus.NONE
    val isComplete: Boolean get() = name.isNotBlank() && phone.isNotBlank()
}
