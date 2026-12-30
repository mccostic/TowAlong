package com.towalong.app.maps

import com.towalong.app.data.Trip
import com.towalong.app.model.LatLng
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

class EtaTest {
    private val start = LatLng(46.0, -64.0)
    private val end = LatLng(46.1, -64.0)
    private val trip = Trip(listOf(start, end), 10.minutes)

    @Test
    fun theTimeLeftShrinksWithTheRoad() {
        assertEquals(10.minutes, etaFor(trip, start).time)
        val half = etaFor(trip, LatLng(46.05, -64.0))
        assertTrue(abs((half.time - 5.minutes).inWholeSeconds) <= 2, "$half")
        assertTrue(abs(half.km - 5.56) < 0.1, "$half")
        assertTrue(etaFor(trip, end).time < 1.minutes)
    }

    @Test
    fun aTruckThatHasTurnedOffNeedsAFreshRoad() {
        assertFalse(trip.isLeftBy(LatLng(46.05, -64.0005)))
        assertTrue(trip.isLeftBy(LatLng(46.05, -64.01)))
    }
}
