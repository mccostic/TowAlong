package com.towalong.app.model

enum class VehicleClass { MOTORCYCLE, CAR, SUV, PICKUP, VAN }

data class Vehicle(
    val description: String,
    val vehicleClass: VehicleClass,
    val weightKg: Int,
    /** False when a wheel is missing or locked, or the car can't be put in neutral. */
    val rolls: Boolean,
)

enum class TruckType { FLATBED, WHEEL_LIFT }

data class Truck(val type: TruckType, val maxWeightKg: Int) {
    fun canCarry(vehicle: Vehicle): Boolean {
        if (vehicle.weightKg > maxWeightKg) return false
        val needsFlatbed = !vehicle.rolls || vehicle.vehicleClass == VehicleClass.MOTORCYCLE
        return !needsFlatbed || type == TruckType.FLATBED
    }
}
