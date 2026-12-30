package com.towalong.app.maps

import com.towalong.app.model.LatLng
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TruckMotionTest {
    // North, then a turn east.
    private val start = LatLng(46.0, -64.0)
    private val corner = LatLng(46.01, -64.0)
    private val end = LatLng(46.01, -63.985)
    private val road = listOf(start, corner, end)

    private fun near(expected: LatLng, actual: LatLng) =
        assertTrue(abs(expected.lat - actual.lat) < 0.0002 && abs(expected.lng - actual.lng) < 0.0002, "$actual")

    @Test
    fun betweenTwoPlacesOnTheRoadItGoesRoundTheCorner() {
        val way = wayBetween(LatLng(46.005, -64.0), LatLng(46.01, -63.99), road)
        assertTrue(way.any { abs(it.lat - corner.lat) < 0.0002 && abs(it.lng - corner.lng) < 0.0002 })
        near(LatLng(46.005, -64.0), way.first())
        near(LatLng(46.01, -63.99), way.last())
    }

    @Test
    fun offTheRoadItGoesStraight() {
        val off = LatLng(46.005, -63.99)
        assertEquals(listOf(start, off), wayBetween(start, off, road))
    }

    @Test
    fun itFacesTheWayItIsGoing() {
        assertEquals(0f, along(road, 0f).second)
        assertEquals(0f, along(road, 0.2f).second)
        assertTrue(abs(along(road, 0.9f).second - 90f) < 1f)
        near(end, along(road, 1f).first)
    }

    @Test
    fun onlyTheRoadAheadIsLeft() {
        val left = remaining(road, corner)
        near(corner, left.first())
        near(end, left.last())
        assertEquals(road, remaining(road, LatLng(46.5, -64.5)))
    }
}
