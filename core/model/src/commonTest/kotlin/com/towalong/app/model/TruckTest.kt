package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TruckTest {

    private val car = Vehicle("Honda", "Civic", "", VehicleClass.CAR, 1500, VehicleStatus.RUNS)

    @Test
    fun severalVehiclesNeedAFlatbedThatCanCarryThemAll() {
        val flatbed = Truck(TruckType.FLATBED, 3500)
        assertTrue(flatbed.canCarry(listOf(car, car)))
        assertFalse(flatbed.canCarry(listOf(car, car, car)))
        assertTrue(Truck(TruckType.WHEEL_LIFT, 3500).canCarry(car))
        assertFalse(Truck(TruckType.WHEEL_LIFT, 3500).canCarry(listOf(car, car)))
    }
}
