package com.towalong.app.model

enum class VehicleClass { MOTORCYCLE, CAR, SUV, PICKUP, VAN }

/** How much the vehicle can do for itself, which decides what truck can take it. */
enum class VehicleStatus {
    /** Starts and drives. */
    RUNS,
    /** Doesn't start, but can be put in neutral and rolled. */
    ROLLS,
    /** Has to be lifted on. */
    IMMOBILE,
}

/** Length, width and height. */
data class VehicleSize(val lengthCm: Int, val widthCm: Int, val heightCm: Int)

data class Vehicle(
    val make: String,
    val model: String,
    /** What is wrong with it, in the customer's words. */
    val problem: String,
    val vehicleClass: VehicleClass,
    val weightKg: Int,
    val status: VehicleStatus,
    val year: Int? = null,
    /** Null when the model's size isn't published. */
    val size: VehicleSize? = null,
) {
    val name: String get() = listOfNotNull(year, make, model).joinToString(" ")

    /** False when a wheel is missing or locked, or the car can't be put in neutral. */
    val rolls: Boolean get() = status != VehicleStatus.IMMOBILE
}

enum class TruckType { FLATBED, WHEEL_LIFT }

data class Truck(val type: TruckType, val maxWeightKg: Int) {
    fun canCarry(vehicle: Vehicle): Boolean {
        if (vehicle.weightKg > maxWeightKg) return false
        val needsFlatbed = !vehicle.rolls || vehicle.vehicleClass == VehicleClass.MOTORCYCLE
        return !needsFlatbed || type == TruckType.FLATBED
    }
}
