package com.towalong.app.maps

import com.towalong.app.model.LatLng
import kotlin.test.Test
import kotlin.test.assertEquals

class TrucksMapTest {
    @Test
    fun trucksOnTheSameSpotAreSetApart() {
        val here = LatLng(46.0878, -64.7782)
        val marks = listOf("a", "b", "c").map { TruckMark(it, here, here, it) }
        val shown = spread(marks).map { it.at }
        assertEquals(here, shown.first())
        assertEquals(3, shown.distinct().size)
    }
}
