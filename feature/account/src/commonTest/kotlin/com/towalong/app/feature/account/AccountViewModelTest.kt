package com.towalong.app.feature.account

import com.towalong.app.data.ViewSettings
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
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {
    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aCompanysDetailsAppearOnceItRegisters() = runTest {
        val backend = DemoBackend()
        backend.saveContact("Bo", "5065550124", Role.TOWING_COMPANY)
        val viewModel = AccountViewModel(backend, backend, backend, ViewSettings())
        assertNull(viewModel.state.value.company)

        val papers = DocumentKind.entries.associateWith { DocumentFile("a.pdf", byteArrayOf(1)) }
        backend.applyAsProvider("Bo Towing", Truck(TruckType.FLATBED, 3500), papers)
        assertEquals("Bo Towing", viewModel.state.value.company?.businessName)
    }
}
