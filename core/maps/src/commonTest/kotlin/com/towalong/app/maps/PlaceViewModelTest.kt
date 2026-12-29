package com.towalong.app.maps

import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.TownPlaces
import com.towalong.app.model.AppError
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PlaceViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val refused = object : DeviceLocation {
        override suspend fun current(): Outcome<LatLng> = Outcome.Failure(AppError.NotAllowed)
    }
    private val model = PlaceViewModel(TownPlaces, refused)
    private val spot = LatLng(46.09, -64.78)

    @Test
    fun theAddressUnderThePinKeepsTheExactSpot() = runTest(dispatcher) {
        model.onIntent(PlaceIntent.MapMoved(spot))
        advanceUntilIdle()
        assertEquals("Near Moncton", model.state.value.pin?.name)
        assertEquals(spot, model.state.value.pin?.location)
    }

    @Test
    fun notKnowingWhereThePhoneIsDoesNotComplain() = runTest(dispatcher) {
        model.onIntent(PlaceIntent.Opened)
        advanceUntilIdle()
        assertNull(model.state.value.error)
    }

    @Test
    fun startingOverForgetsTheSearch() = runTest(dispatcher) {
        model.onIntent(PlaceIntent.Typed("Monc"))
        model.onIntent(PlaceIntent.Reset)
        advanceUntilIdle()
        assertEquals(PlaceState(), model.state.value)
    }
}
