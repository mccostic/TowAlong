package com.towalong.app.feature.settings

import com.towalong.app.data.KeyValueStore
import com.towalong.app.data.LanguageSettings
import com.towalong.app.data.ViewSettings
import com.towalong.app.data.demo.DemoBackend
import com.towalong.app.model.AppLanguage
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
        val viewModel = SettingsViewModel(backend, LanguageSettings(), ViewSettings(), backend)
        assertFalse(viewModel.state.value.canSave)

        val bigger = Truck(TruckType.WHEEL_LIFT, 5000)
        viewModel.onIntent(SettingsIntent.TruckChanged(bigger))
        viewModel.onIntent(SettingsIntent.SaveTruck)
        assertEquals(bigger, viewModel.state.value.company?.truck)
        assertTrue(viewModel.state.value.saved)
    }

    @Test
    fun theTruckStaysAsItIsWhileOnAJob() = runTest {
        val backend = DemoBackend()
        backend.saveContact("Bo", "5065550124", Role.TOWING_COMPANY)
        val papers = DocumentKind.entries.associateWith { DocumentFile("a.pdf", byteArrayOf(1)) }
        val truck = Truck(TruckType.FLATBED, 3500)
        backend.applyAsProvider("Bo Towing", truck, papers)
        val viewModel = SettingsViewModel(backend, LanguageSettings(), ViewSettings(), backend)
        viewModel.onIntent(SettingsIntent.TruckChanged(Truck(TruckType.WHEEL_LIFT, 5000)))
        assertTrue(viewModel.state.value.canSave)

        backend.quote("demo-job", 150, "")

        assertTrue(viewModel.state.value.onJob)
        assertEquals(truck, viewModel.state.value.truck)
        assertFalse(viewModel.state.value.canSave)
    }

    @Test
    fun theChosenLanguageIsKept() = runTest {
        val written = mutableMapOf<String, String>()
        val store = object : KeyValueStore {
            override fun get(key: String) = written[key]

            override fun set(key: String, value: String) {
                written[key] = value
            }
        }
        val backend = DemoBackend()
        val viewModel = SettingsViewModel(backend, LanguageSettings(store), ViewSettings(), backend)
        viewModel.onIntent(SettingsIntent.LanguageChanged(AppLanguage.FRENCH))
        assertEquals("fr", written["language"])
        assertEquals(AppLanguage.FRENCH, viewModel.state.value.language)
        // A new run of the app reads it back.
        assertEquals(AppLanguage.FRENCH, LanguageSettings(store).language.value)
    }
}
