package com.towalong.app.firebase

import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderDetails
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Quote
import com.towalong.app.model.Role
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import kotlin.time.Instant

/*
 * `users/{uid}`, `companies/{uid}`, `trips/{uid}` and `jobs/{id}` with its `contacts`. firestore.rules checks
 * these field names; change them together.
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
        documents = DocumentKind.entries.filter { (data["documents"] as? Map<*, *>)?.containsKey(it.name) == true }.toSet(),
        availableAt = if (name != null && lat != null && lng != null) Place(name, LatLng(lat, lng)) else null,
        availableRadiusKm = (data["availableRadiusKm"] as? Number)?.toInt() ?: 50,
        takingWork = data["takingWork"] != false,
    )
}

private fun Map<String, Any?>.text(key: String) = this[key] as? String ?: ""
private fun Map<String, Any?>.whole(key: String) = (this[key] as? Number)?.toLong() ?: 0L
private fun Map<String, Any?>.decimal(key: String) = (this[key] as? Number)?.toDouble() ?: 0.0

/** iOS can hand a boolean back as a number. */
private fun Map<String, Any?>.flag(key: String) = this[key].let { it == true || (it as? Number)?.toInt() == 1 }

private fun Place.fields(prefix: String) = mapOf("${prefix}Name" to name, "${prefix}Lat" to location.lat, "${prefix}Lng" to location.lng)

private fun Map<String, Any?>.place(prefix: String) =
    Place(text("${prefix}Name"), LatLng(decimal("${prefix}Lat"), decimal("${prefix}Lng")), text("${prefix}City"))

internal fun tripFields(trip: Trip): Map<String, Any?> = buildMap {
    put("providerName", trip.providerName)
    putAll(trip.origin.fields("origin"))
    putAll(trip.destination.fields("destination"))
    // Firestore has no list of lists, so the road is latitude, longitude, latitude, longitude...
    put("route", trip.route.flatMap { listOf(it.lat, it.lng) })
    put("departure", trip.departure.toEpochMilliseconds())
    put("truckType", trip.truck.type.name)
    put("maxWeightKg", trip.truck.maxWeightKg)
    put("maxDetourKm", trip.maxDetourKm)
    trip.priceCad?.let { put("priceCad", it) }
}

/** Null if it has no road to match against. A trip is stored under its provider's id. */
internal fun tripOf(providerId: String, data: Map<String, Any?>): Trip? {
    val route = (data["route"] as? List<*>).orEmpty().mapNotNull { (it as? Number)?.toDouble() }
        .chunked(2).filter { it.size == 2 }.map { LatLng(it[0], it[1]) }
    if (route.isEmpty()) return null
    return Trip(
        id = providerId,
        providerId = providerId,
        providerName = data.text("providerName"),
        origin = data.place("origin"),
        destination = data.place("destination"),
        route = route,
        departure = Instant.fromEpochMilliseconds(data.whole("departure")),
        truck = Truck(
            TruckType.entries.find { it.name == data["truckType"] } ?: TruckType.WHEEL_LIFT,
            data.whole("maxWeightKg").toInt(),
        ),
        maxDetourKm = data.whole("maxDetourKm").toInt(),
        priceCad = (data["priceCad"] as? Number)?.toInt(),
    )
}

private fun Vehicle.fields(): Map<String, Any?> = mapOf(
    "make" to make,
    "model" to model,
    "problem" to problem,
    "vehicleClass" to vehicleClass.name,
    "weightKg" to weightKg,
    "rolls" to rolls,
    "condition" to status.name,
    "year" to (year ?: 0),
    "lengthCm" to (size?.lengthCm ?: 0),
    "widthCm" to (size?.widthCm ?: 0),
    "heightCm" to (size?.heightCm ?: 0),
)

private fun Map<*, *>.paths(): List<String> = (this["photos"] as? List<*>)?.filterIsInstance<String>().orEmpty()

private fun vehicleOf(data: Map<String, Any?>) = Vehicle(
    make = data.text("make"),
    model = data.text("model"),
    problem = data.text("problem"),
    vehicleClass = VehicleClass.entries.find { it.name == data["vehicleClass"] } ?: VehicleClass.CAR,
    weightKg = data.whole("weightKg").toInt(),
    // Jobs from before there were three conditions only say whether it rolls.
    status = VehicleStatus.entries.find { it.name == data["condition"] }
        ?: if (data.flag("rolls")) VehicleStatus.ROLLS else VehicleStatus.IMMOBILE,
    year = data.whole("year").toInt().takeIf { it > 0 },
    size = data.whole("lengthCm").toInt().takeIf { it > 0 }
        ?.let { VehicleSize(it, data.whole("widthCm").toInt(), data.whole("heightCm").toInt()) },
)

/** A new, unclaimed job. An empty string stands for "nobody", which a query can ask for. */
internal fun jobFields(job: Job): Map<String, Any?> = buildMap {
    val request = job.request
    put("customerId", job.customerId)
    put("providerId", job.providerId.orEmpty())
    put("offeredTo", job.offeredTo.orEmpty())
    put("tripId", job.tripId.orEmpty())
    put("status", job.status.name)
    put("createdAt", job.createdAt.toEpochMilliseconds())
    put("scheduledFor", request.scheduledFor?.toEpochMilliseconds() ?: 0L)
    put("note", request.note)
    // Only on a request asked again.
    request.repeatOf?.let { put("repeatOf", it) }
    putAll(request.pickup.fields("pickup"))
    putAll(request.dropoff.fields("dropoff"))
    // The towns apart, for showing without the addresses.
    put("pickupCity", request.pickup.city)
    put("dropoffCity", request.dropoff.city)
    putAll(request.vehicle.fields())
    // Left out when there is only one.
    if (request.moreVehicles.isNotEmpty()) {
        put("moreVehicles", request.moreVehicles.mapIndexed { i, vehicle -> vehicle.fields() + ("photos" to job.photosOf(i + 1)) })
    }
    put("photos", job.photosOf(0))
    put("deliveryPhoto", job.deliveryPhoto.orEmpty())
    put("rating", job.rating ?: 0)
}

internal fun jobOf(id: String, data: Map<String, Any?>): Job = Job(
    id = id,
    customerId = data.text("customerId"),
    request = TowRequest(
        pickup = data.place("pickup"),
        dropoff = data.place("dropoff"),
        vehicle = vehicleOf(data),
        moreVehicles = (data["moreVehicles"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { found ->
            vehicleOf(found.entries.associate { it.key.toString() to it.value })
        },
        note = data.text("note"),
        repeatOf = data.text("repeatOf").ifEmpty { null },
        scheduledFor = data.whole("scheduledFor").takeIf { it > 0 }?.let(Instant::fromEpochMilliseconds),
    ),
    // Something unrecognised is read as cancelled, which offers no actions.
    status = JobStatus.entries.find { it.name == data["status"] } ?: JobStatus.CANCELLED,
    createdAt = Instant.fromEpochMilliseconds(data.whole("createdAt")),
    providerId = data.text("providerId").ifEmpty { null },
    offeredTo = data.text("offeredTo").ifEmpty { null },
    tripId = data.text("tripId").ifEmpty { null },
    declinedBy = data.text("declinedBy").ifEmpty { null },
    rating = data.whole("rating").toInt().takeIf { it > 0 },
    photos = listOf(data.paths()) +
        (data["moreVehicles"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { it.paths() },
    deliveryPhoto = data.text("deliveryPhoto").ifEmpty { null },
    priceCad = data.whole("priceCad").toInt().takeIf { it > 0 },
    stopsBefore = data.whole("stopsBefore").toInt(),
)

internal fun quoteOf(data: Map<String, Any?>): Quote = Quote(
    providerId = data.text("providerId"),
    company = data.text("company"),
    priceCad = data.whole("priceCad").toInt(),
    note = data.text("note"),
    createdAt = Instant.fromEpochMilliseconds(data.whole("createdAt")),
)
