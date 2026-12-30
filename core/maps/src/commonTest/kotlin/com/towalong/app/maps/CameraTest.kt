package com.towalong.app.maps

import com.towalong.app.model.LatLng
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraTest {
    @Test
    fun theViewIsCentredBetweenTheEndsAndZoomsOutForLongerTrips() {
        val city = sceneFor(listOf(LatLng(46.09, -64.78), LatLng(46.10, -64.70)))
        val province = sceneFor(listOf(LatLng(46.09, -64.78), LatLng(45.96, -66.64)))
        assertEquals(-65.71, province.center.lng, 0.01)
        assertTrue(province.zoom < city.zoom)
    }

    @Test
    fun aSinglePointIsShownClose() = assertEquals(14.0, sceneFor(listOf(LatLng(46.0, -64.0))).zoom)

    @Test
    fun twoPlacesAreFittedToTheMapAndOneIsNot() {
        val places = listOf(LatLng(46.09, -64.78), LatLng(45.96, -66.64))
        assertEquals(places, sceneFor(places).fit)
        assertEquals(emptyList(), sceneFor(places.take(1)).fit)
    }
}
