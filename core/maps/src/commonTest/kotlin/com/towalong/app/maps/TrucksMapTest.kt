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

    @Test
    fun theTrucksAreInTheMiddle() {
        val truck = LatLng(45.96, -66.64)
        assertEquals(truck, trucksScene(listOf(TruckMark("a", truck, truck, "a"))).center)

        val other = LatLng(45.98, -66.60)
        val both = trucksScene(listOf(TruckMark("a", truck, truck, "a"), TruckMark("b", other, other, "b")))
        assertEquals(LatLng((truck.lat + other.lat) / 2, (truck.lng + other.lng) / 2), both.center)
    }
}
