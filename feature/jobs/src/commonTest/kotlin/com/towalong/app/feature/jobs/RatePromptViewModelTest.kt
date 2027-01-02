package com.towalong.app.feature.jobs

import com.towalong.app.data.JobRepository
import com.towalong.app.data.ViewSettings
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.VehicleStatus
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class RatePromptViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private val here = Place("Moncton", LatLng(46.09, -64.78))

    private fun job(id: String, rating: Int? = null) = Job(
        id,
        "me",
        TowRequest(here, here, Vehicle("Mazda", "3", "", VehicleClass.CAR, 1300, VehicleStatus.ROLLS)),
        JobStatus.DELIVERED,
        Clock.System.now(),
        rating = rating,
    )

    private val finished = MutableStateFlow(emptyList<Job>())
    private val rated = mutableListOf<Pair<String, Int>>()
    private val jobs = object : JobRepository by DemoBackend() {
        override fun observeHistory(from: Instant, until: Instant): Flow<Outcome<List<Job>>> = finished.map { Outcome.Success(it) }

        override suspend fun rate(jobId: String, stars: Int): Outcome<Unit> {
            rated += jobId to stars
            return Outcome.Success(Unit)
        }
    }

    @Test
    fun aDeliveryIsAskedAboutAsItHappensAndOnlyOnce() {
        val views = ViewSettings()
        val viewModel = RatePromptViewModel(jobs, views, Clock.System)
        finished.value = listOf(job("rated", rating = 4))
        assertNull(viewModel.state.value.job)

        finished.value = listOf(job("new"), job("older"))
        assertEquals("new", viewModel.state.value.job?.id)
        viewModel.onIntent(RateIntent.Rate(5))
        assertEquals(listOf("new" to 5), rated)
        assertNull(viewModel.state.value.job)

        // Opening the app again asks about neither of them.
        assertNull(RatePromptViewModel(jobs, views, Clock.System).state.value.job)
    }

    @Test
    fun aQuestionPutOffIsNotPutAgain() {
        val viewModel = RatePromptViewModel(jobs, ViewSettings(), Clock.System)
        finished.value = listOf(job("new"))
        viewModel.onIntent(RateIntent.Later)
        finished.value = listOf(job("new"), job("rated", rating = 3))
        assertNull(viewModel.state.value.job)
    }
}
