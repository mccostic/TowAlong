package com.towalong.app.feature.request

import app.cash.turbine.test
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Outcome
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleSize
import com.towalong.app.model.VehicleStatus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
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

    private var time = Instant.parse("2027-01-10T12:00:00Z")

    private val clock = object : Clock {
        override fun now() = time
    }

    private fun viewModel(): RequestViewModel {
        val backend = DemoBackend(clock)
        return RequestViewModel(backend, backend, clock, catalog)
    }

    private var listFails = false

    private val catalog = object : VehicleCatalog {
        override suspend fun makes(vehicleClass: VehicleClass): Outcome<List<String>> =
            if (listFails) Outcome.Failure(AppError.Network) else Outcome.Success(listOf("Honda"))

        override suspend fun models(make: String, vehicleClass: VehicleClass): Outcome<List<String>> = Outcome.Success(listOf("Civic"))

        override suspend fun specs(make: String, model: String, year: Int): Outcome<VehicleSpecs?> =
            Outcome.Success(VehicleSpecs(1324, 1244, VehicleSize(463, 188, 142)).takeIf { year == 2020 })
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
        year = 2020,
        status = VehicleStatus.ROLLS,
        problem = "Flat battery",
    )

    @Test
    fun searchingShowsMatchesAndEditingClearsThem() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.Search)
        assertEquals(1, assertNotNull(viewModel.state.value.matches).size)

        viewModel.onIntent(RequestIntent.Edit(form.copy(status = VehicleStatus.IMMOBILE)))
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
        viewModel.onIntent(RequestIntent.Edit(form.copy(scheduledFor = time - 1.minutes)))
        viewModel.onIntent(RequestIntent.Search)
        assertIs<AppError.Invalid>(viewModel.state.value.error)
    }

    @Test
    fun aTimeThatPassesWhileTheFormIsOpenIsRefusedOnSending() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form.copy(scheduledFor = time + 5.minutes)))
        viewModel.onIntent(RequestIntent.Search)
        assertNull(viewModel.state.value.error)

        time += 6.minutes
        viewModel.onIntent(RequestIntent.SendToNearby)
        assertIs<AppError.Invalid>(viewModel.state.value.error)
        assertEquals("Honda", viewModel.state.value.form.make)
    }

    @Test
    fun theWeightFollowsTheModelAndYear() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        assertEquals(1324, viewModel.state.value.specs?.weightKg)

        viewModel.onIntent(RequestIntent.Edit(form.copy(year = 1999)))
        assertNull(viewModel.state.value.specs)
    }

    @Test
    fun eachStepHasToBeFilledBeforeTheNext() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Next)
        assertEquals(RequestStep.ROUTE, viewModel.state.value.step)

        viewModel.onIntent(RequestIntent.Edit(form.copy(year = null, status = null)))
        viewModel.onIntent(RequestIntent.Next)
        viewModel.onIntent(RequestIntent.Next)
        assertEquals(RequestStep.VEHICLE, viewModel.state.value.step)

        viewModel.onIntent(RequestIntent.Edit(form.copy(status = null)))
        viewModel.onIntent(RequestIntent.Next)
        viewModel.onIntent(RequestIntent.Next)
        assertEquals(RequestStep.CONDITION, viewModel.state.value.step)

        viewModel.onIntent(RequestIntent.Edit(form.copy(status = VehicleStatus.RUNS, problem = "")))
        viewModel.onIntent(RequestIntent.Next)
        viewModel.onIntent(RequestIntent.Next)
        assertEquals(RequestStep.SUMMARY, viewModel.state.value.step)

        viewModel.onIntent(RequestIntent.Back)
        assertEquals(RequestStep.EXTRAS, viewModel.state.value.step)
    }

    @Test
    fun onlyPicturesUpToTheLimitAreKept() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.AddPhotos(listOf(DocumentFile("a.pdf", byteArrayOf(1)))))
        assertEquals(0, viewModel.state.value.form.photos.size)
        assertIs<AppError.Invalid>(viewModel.state.value.error)

        viewModel.onIntent(RequestIntent.AddPhotos(List(6) { DocumentFile("a.jpg", byteArrayOf(1)) }))
        assertEquals(4, viewModel.state.value.form.photos.size)
        viewModel.onIntent(RequestIntent.RemovePhoto(0))
        assertEquals(3, viewModel.state.value.form.photos.size)
    }

    @Test
    fun moreVehiclesCanBeAddedChangedAndTakenOff() {
        val viewModel = viewModel()
        fun names() = viewModel.state.value.form.let { form -> form.added.map { it.vehicle.model } + form.model }
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.AddVehicle)
        assertEquals(RequestStep.VEHICLE, viewModel.state.value.step)
        assertEquals(listOf("Civic", ""), names())
        // The published weight went with it.
        assertEquals(1324, viewModel.state.value.form.added.single().vehicle.weightKg)
        assertEquals(form.pickup, viewModel.state.value.form.pickup)

        val second = viewModel.state.value.form.copy(make = "Honda", model = "CR-V", year = 2020, status = VehicleStatus.RUNS)
        viewModel.onIntent(RequestIntent.Edit(second))
        viewModel.onIntent(RequestIntent.EditVehicle(0))
        assertEquals(listOf("CR-V", "Civic"), names())
        assertEquals("Flat battery", viewModel.state.value.form.problem)
        assertEquals(1324, viewModel.state.value.specs?.weightKg)

        viewModel.onIntent(RequestIntent.RemoveVehicle(1))
        assertEquals(listOf("CR-V"), names())
        assertEquals(VehicleStatus.RUNS, viewModel.state.value.form.status)
    }

    @Test
    fun eachVehicleKeepsItsOwnPictures() {
        val viewModel = viewModel()
        fun picture(name: String) = DocumentFile(name, byteArrayOf(1))
        fun shown() = viewModel.state.value.form.photos.map { it.name }
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.AddPhotos(listOf(picture("civic.jpg"))))
        viewModel.onIntent(RequestIntent.AddVehicle)
        assertEquals(emptyList(), shown())

        viewModel.onIntent(
            RequestIntent.Edit(viewModel.state.value.form.copy(make = "Honda", model = "CR-V", year = 2020, status = VehicleStatus.RUNS)),
        )
        viewModel.onIntent(RequestIntent.AddPhotos(listOf(picture("crv.jpg"))))
        viewModel.onIntent(RequestIntent.EditVehicle(0))
        assertEquals(listOf("civic.jpg"), shown())

        // Taking a vehicle off takes its pictures with it.
        viewModel.onIntent(RequestIntent.RemoveVehicle(1))
        assertEquals(listOf("crv.jpg"), shown())
        assertEquals(emptyList(), viewModel.state.value.form.added)
    }

    @Test
    fun startingAnotherVehicleCanBeCalledOff() {
        val viewModel = viewModel()
        viewModel.onIntent(RequestIntent.Edit(form))
        viewModel.onIntent(RequestIntent.AddVehicle)
        viewModel.onIntent(RequestIntent.RemoveVehicle(1))
        assertEquals(form, viewModel.state.value.form)
        assertEquals(RequestStep.CONDITION, viewModel.state.value.step)
    }

    @Test
    fun noMoreThanFourVehiclesGoOnOneRequest() {
        val viewModel = viewModel()
        repeat(6) {
            viewModel.onIntent(RequestIntent.Edit(form.copy(added = viewModel.state.value.form.added)))
            viewModel.onIntent(RequestIntent.AddVehicle)
        }
        assertEquals(3, viewModel.state.value.form.added.size)
    }

    @Test
    fun theReducerAloneDecidesState() {
        val busy = viewModel().reduce(RequestState(form), RequestMutation.Working)
        assertEquals(RequestState(form, busy = true), busy)
    }
}
