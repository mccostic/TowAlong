package com.towalong.app.firebase

import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import kotlinx.serialization.Serializable

/** `users/{uid}`. firestore.rules checks these field names; change them together. */
@Serializable
internal data class UserDocument(val name: String, val phone: String, val role: Role)

/** `companies/{uid}`. [status] is changed only by an administrator. */
@Serializable
internal data class CompanyDocument(
    val businessName: String,
    val truckType: TruckType,
    val maxWeightKg: Int,
    val status: ProviderStatus,
    val availableName: String? = null,
    val availableLat: Double? = null,
    val availableLng: Double? = null,
    val availableRadiusKm: Int = 50,
) {
    fun toModel() = ProviderDetails(
        businessName = businessName,
        truck = Truck(truckType, maxWeightKg),
        status = status,
        availableAt = if (availableName != null && availableLat != null && availableLng != null) {
            Place(availableName, LatLng(availableLat, availableLng))
        } else {
            null
        },
        availableRadiusKm = availableRadiusKm,
    )
}

internal fun profileOf(userId: String, user: UserDocument?, company: CompanyDocument?) = Profile(
    userId = userId,
    name = user?.name.orEmpty(),
    phone = user?.phone.orEmpty(),
    role = user?.role,
    provider = company?.toModel(),
)
