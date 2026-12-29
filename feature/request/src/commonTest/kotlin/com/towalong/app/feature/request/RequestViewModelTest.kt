package com.towalong.app.feature.request

import app.cash.turbine.test
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.VehicleClass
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
        return RequestViewModel(backend, backend, clock, catalog)
    }

    private var listFails = false

    private val catalog = object : VehicleCatalog {
        override suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>> =
            if (listFails) Outcome.Failure(AppError.Network) else Outcome.Success(listOf("Honda"))

        override suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>> =
            Outcome.Success(listOf("Civic"))
    }

    @Test
    fun changingTheMakeOrKindOfVehicleClearsWhatHangsOffIt() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.LoadMakes)
        viewModel.onIntent(RequestIntent.LoadModels)
        assertEquals(listOf("Civic"), viewModel.state.value.models.items)

        viewModel.onIntent(RequestIntent.Edit(form.copy(make = "Mazda")))
        assertEquals("", viewModel.state.value.form.model)
        assertEquals(Choices(), viewModel.state.value.models)
        assertEquals(listOf("Honda"), viewModel.state.value.makes.items)

        viewModel.onIntent(RequestIntent.Edit(viewModel.state.value.form.copy(vehicleClass = VehicleClass.PICKUP)))
        assertEquals("", viewModel.state.value.form.make)
        assertEquals(Choices(), viewModel.state.value.makes)
    }

    @Test
    fun aListThatFailedCanBeAskedForAgain() {
        val viewModel = viewModel()
        listFails = true
        viewModel.onIntent(RequestIntent.LoadMakes)
        assertEquals(Choices(failed = true), viewModel.state.value.makes)

        listFails = false
        viewModel.onIntent(RequestIntent.LoadMakes)
        assertEquals(listOf("Honda"), viewModel.state.value.makes.items)
    }

    private val form = RequestForm(
        pickup = RoadNetwork.town("Salisbury"),
        dropoff = RoadNetwork.town("Fredericton"),
        make = "Honda",
        model = "Civic",
        problem = "Flat battery",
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
