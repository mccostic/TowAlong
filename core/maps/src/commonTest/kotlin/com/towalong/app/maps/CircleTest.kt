package com.towalong.app.maps

import com.towalong.app.model.LatLng
import com.towalong.app.model.distanceKmTo
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CircleTest {
    @Test
    fun headingsGoClockwiseFromNorth() {
        val here = LatLng(46.0, -64.0)
        assertEquals(0f, here.headingTo(LatLng(47.0, -64.0)))
        assertEquals(90f, here.headingTo(LatLng(46.0, -63.0)))
        assertEquals(270f, here.headingTo(LatLng(46.0, -65.0)))
    }

    @Test
    fun everyPointIsTheRadiusAwayAndTheRingCloses() {
        val moncton = LatLng(46.0878, -64.7782)
        val ring = circleAround(moncton, 50.0)
        assertEquals(ring.first(), ring.last())
        assertTrue(ring.all { abs(moncton.distanceKmTo(it) - 50.0) < 0.5 })
    }
}
