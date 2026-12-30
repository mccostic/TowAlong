package com.towalong.app.feature.settings

import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aTruckChangeIsSaved() = runTest {
        val backend = DemoBackend()
        backend.saveContact("Bo", "5065550124", Role.TOWING_COMPANY)
        val papers = DocumentKind.entries.associateWith { DocumentFile("a.pdf", byteArrayOf(1)) }
        backend.applyAsProvider("Bo Towing", Truck(TruckType.FLATBED, 3500), papers)
        val viewModel = SettingsViewModel(backend)
        assertFalse(viewModel.state.value.canSave)

        val bigger = Truck(TruckType.WHEEL_LIFT, 5000)
        viewModel.onIntent(SettingsIntent.TruckChanged(bigger))
        viewModel.onIntent(SettingsIntent.SaveTruck)
        assertEquals(bigger, viewModel.state.value.company?.truck)
        assertTrue(viewModel.state.value.saved)
    }
}
