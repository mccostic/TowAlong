package com.towalong.app.supabase

import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The JSON shapes returned by the functions in supabase/migrations. */
@Serializable
internal data class ProfileRow(
    @SerialName("user_id") val userId: String,
    val name: String,
    val phone: String,
    val provider: ProviderRow? = null,
) {
    fun toModel() = Profile(userId, name, phone, provider?.toModel())
}

@Serializable
internal data class ProviderRow(
    @SerialName("business_name") val businessName: String,
    @SerialName("truck_type") val truckType: TruckType,
    @SerialName("max_weight_kg") val maxWeightKg: Int,
    val status: ProviderStatus,
    val documents: List<DocumentKind> = emptyList(),
    @SerialName("available_name") val availableName: String? = null,
    @SerialName("available_lat") val availableLat: Double? = null,
    @SerialName("available_lng") val availableLng: Double? = null,
    @SerialName("available_radius_km") val availableRadiusKm: Int = 50,
) {
    fun toModel() = ProviderDetails(
        businessName = businessName,
        truck = Truck(truckType, maxWeightKg),
        status = status,
        documents = documents.toSet(),
        availableAt = if (availableName != null && availableLat != null && availableLng != null) {
            Place(availableName, LatLng(availableLat, availableLng))
        } else {
            null
        },
        availableRadiusKm = availableRadiusKm,
    )
}

@Serializable
internal data class TripRow(
    val id: String,
    @SerialName("provider_id") val providerId: String,
    @SerialName("provider_name") val providerName: String,
    @SerialName("origin_name") val originName: String,
    @SerialName("destination_name") val destinationName: String,
    /** [lat, lng] pairs in driving order. */
    val route: List<List<Double>>,
    val departure: String,
    @SerialName("truck_type") val truckType: TruckType,
    @SerialName("max_weight_kg") val maxWeightKg: Int,
    @SerialName("max_detour_km") val maxDetourKm: Int,
    @SerialName("price_cad") val priceCad: Int? = null,
    @SerialName("added_minutes") val addedMinutes: Int? = null,
    @SerialName("pickup_off_km") val pickupOffKm: Double? = null,
    @SerialName("dropoff_off_km") val dropoffOffKm: Double? = null,
) {
    fun toModel(): Trip {
        val points = route.map { LatLng(it[0], it[1]) }
        return Trip(
            id = id, providerId = providerId, providerName = providerName,
            origin = Place(originName, points.first()), destination = Place(destinationName, points.last()),
            route = points, departure = Instant.parse(departure), truck = Truck(truckType, maxWeightKg),
            maxDetourKm = maxDetourKm, priceCad = priceCad,
        )
    }

    fun toMatch() = TripMatch(toModel(), addedMinutes ?: 0, pickupOffKm ?: 0.0, dropoffOffKm ?: 0.0)
}

@Serializable
internal data class JobRow(
    val id: String,
    @SerialName("customer_id") val customerId: String,
    @SerialName("provider_id") val providerId: String? = null,
    @SerialName("offered_to") val offeredTo: String? = null,
    @SerialName("trip_id") val tripId: String? = null,
    val status: JobStatus,
    val rating: Int? = null,
    @SerialName("created_at") val createdAt: String,
    @SerialName("pickup_name") val pickupName: String,
    @SerialName("pickup_lat") val pickupLat: Double,
    @SerialName("pickup_lng") val pickupLng: Double,
    @SerialName("dropoff_name") val dropoffName: String,
    @SerialName("dropoff_lat") val dropoffLat: Double,
    @SerialName("dropoff_lng") val dropoffLng: Double,
    @SerialName("vehicle_description") val vehicleDescription: String,
    @SerialName("vehicle_class") val vehicleClass: VehicleClass,
    @SerialName("weight_kg") val weightKg: Int,
    val rolls: Boolean,
    val note: String = "",
    @SerialName("scheduled_for") val scheduledFor: String? = null,
    @SerialName("contact_name") val contactName: String? = null,
    @SerialName("contact_phone") val contactPhone: String? = null,
) {
    fun toModel() = Job(
        id = id, customerId = customerId, providerId = providerId, offeredTo = offeredTo, tripId = tripId,
        status = status, rating = rating, createdAt = Instant.parse(createdAt),
        contactName = contactName, contactPhone = contactPhone,
        request = TowRequest(
            pickup = Place(pickupName, LatLng(pickupLat, pickupLng)),
            dropoff = Place(dropoffName, LatLng(dropoffLat, dropoffLng)),
            vehicle = Vehicle(vehicleDescription, vehicleClass, weightKg, rolls),
            note = note,
            scheduledFor = scheduledFor?.let(Instant::parse),
        ),
    )
}
