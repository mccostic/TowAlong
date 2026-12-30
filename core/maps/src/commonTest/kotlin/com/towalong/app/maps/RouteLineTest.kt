package com.towalong.app.maps

import com.towalong.app.model.LatLng
import kotlin.test.Test
import kotlin.test.assertEquals

class RouteLineTest {
    private val road = listOf(LatLng(46.0, -66.0), LatLng(46.0, -65.0), LatLng(46.0, -64.0))

    @Test
    fun theLineIsTracedByDistanceFromItsStart() {
        assertEquals(emptyList(), road.upTo(0f))
        val quarter = road.upTo(0.25f)
        assertEquals(road.first(), quarter.first())
        assertEquals(-65.5, quarter.last().lng, 0.001)
        assertEquals(road, road.upTo(1f))
    }

    @Test
    fun aLongLineIsThinnedButKeepsItsEnds() {
        val long = List(1000) { LatLng(46.0, -66.0 + it / 1000.0) }
        val thinned = long.thinned(100)
        assertEquals(100, thinned.size)
        assertEquals(long.first() to long.last(), thinned.first() to thinned.last())
        assertEquals(road, road.thinned(100))
    }
}
