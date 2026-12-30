package com.towalong.app.maps

import com.towalong.app.model.LatLng
import com.towalong.app.model.distanceKmTo
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CircleTest {
    @Test
    fun everyPointIsTheRadiusAwayAndTheRingCloses() {
        val moncton = LatLng(46.0878, -64.7782)
        val ring = circleAround(moncton, 50.0)
        assertEquals(ring.first(), ring.last())
        assertTrue(ring.all { abs(moncton.distanceKmTo(it) - 50.0) < 0.5 })
    }
}
