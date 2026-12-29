package com.towalong.app.firebase

import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType

/*
 * `users/{uid}` and `companies/{uid}`. firestore.rules checks these field names; change them together.
 * Anything unrecognised is read as absent or as the least trusted value, never as a crash.
 */

internal fun profileOf(
    userId: String,
    user: Map<String, Any?>?,
    company: Map<String, Any?>?,
    knownName: String? = null,
    knownPhone: String? = null,
) = Profile(
    userId = userId,
    name = user?.get("name") as? String ?: knownName.orEmpty(),
    phone = user?.get("phone") as? String ?: knownPhone.orEmpty(),
    role = Role.entries.find { it.name == user?.get("role") },
    provider = company?.let(::providerOf),
)

private fun providerOf(data: Map<String, Any?>): ProviderDetails {
    val name = data["availableName"] as? String
    val lat = (data["availableLat"] as? Number)?.toDouble()
    val lng = (data["availableLng"] as? Number)?.toDouble()
    return ProviderDetails(
        businessName = data["businessName"] as? String ?: "",
        truck = Truck(
            TruckType.entries.find { it.name == data["truckType"] } ?: TruckType.FLATBED,
            (data["maxWeightKg"] as? Number)?.toInt() ?: 0,
        ),
        status = ProviderStatus.entries.find { it.name == data["status"] } ?: ProviderStatus.PENDING,
        availableAt = if (name != null && lat != null && lng != null) Place(name, LatLng(lat, lng)) else null,
        availableRadiusKm = (data["availableRadiusKm"] as? Number)?.toInt() ?: 50,
    )
}
