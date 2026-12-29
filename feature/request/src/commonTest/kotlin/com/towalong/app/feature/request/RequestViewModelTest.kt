package com.towalong.app.feature.request

import app.cash.turbine.test
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.AppError
import com.towalong.app.model.RoadNetwork
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RequestViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val clock = object : Clock {
        override fun now() = Instant.parse("2027-01-10T12:00:00Z")
    }

    private fun viewModel(): RequestViewModel {
        val backend = DemoBackend(clock)
        return RequestViewModel(backend, backend, clock)
    }

    private val form = RequestForm(
        pickup = RoadNetwork.town("Salisbury"),
        dropoff = RoadNetwork.town("Fredericton"),
        description = "Sedan",
    )

    @Test
    fun searchingShowsMatchesAndEditingClearsThem() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.Search)
        assertEquals(1, assertNotNull(viewModel.state.value.matches).size)

        viewModel.onIntent(RequestIntent.Edit(form.copy(rolls = false)))
        assertNull(viewModel.state.value.matches)
    }

    @Test
    fun sendingOpensTheNewJobAndResetsTheForm() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.effects.test {
            viewModel.onIntent(RequestIntent.SendToNearby)
            assertIs<RequestEffect.OpenJob>(awaitItem())
        }
        assertEquals(RequestForm(), viewModel.state.value.form)
    }

    @Test
    fun aTimeThatHasPassedIsRefused() {
        val viewModel = viewModel()
        // Two days ago is in the past in every time zone.
        viewModel.onIntent(RequestIntent.Edit(form.copy(time = When(daysAhead = -2))))
        viewModel.onIntent(RequestIntent.Search)
        assertIs<AppError.Invalid>(viewModel.state.value.error)
    }

    @Test
    fun theReducerAloneDecidesState() {
        val busy = viewModel().reduce(RequestState(form), RequestMutation.Working)
        assertEquals(RequestState(form, busy = true), busy)
    }
}
