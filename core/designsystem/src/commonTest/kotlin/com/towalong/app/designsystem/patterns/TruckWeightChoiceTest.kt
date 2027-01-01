package com.towalong.app.designsystem.patterns

import com.towalong.app.model.Truck
import kotlin.test.Test
import kotlin.test.assertEquals

class TruckWeightChoiceTest {
    @Test
    fun theSliderReachesEveryKindOfTruck() {
        assertEquals(Truck.WEIGHT_KG.first, TRUCK_WEIGHTS.first())
        assertEquals(Truck.WEIGHT_KG.last, TRUCK_WEIGHTS.last())
        assertEquals(3500, TRUCK_WEIGHTS[stopFor(3500)])
        assertEquals(3800, TRUCK_WEIGHTS[stopFor(3750 + 1)])
    }
}
