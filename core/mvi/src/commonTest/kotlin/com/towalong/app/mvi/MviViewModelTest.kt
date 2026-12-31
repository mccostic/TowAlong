package com.towalong.app.mvi

import app.cash.turbine.test
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class MviViewModelTest {
    private val gate = CompletableDeferred<Unit>()
    private var saves = 0

    private inner class Counter : MviViewModel<String, Int, Int, String>(0) {
        override fun handle(intent: String) {
            when (intent) {
                "add" -> mutate(1)

                "announce" -> emit("done")

                "save" -> launchOnce("save") {
                    saves++
                    gate.await()
                }
            }
        }

        override fun reduce(state: Int, mutation: Int) = state + mutation
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun mutationsGoThroughTheReducer() {
        val viewModel = Counter()
        viewModel.onIntent("add")
        viewModel.onIntent("add")
        assertEquals(2, viewModel.state.value)
    }

    @Test
    fun anEffectSentBeforeAnyoneListensIsDeliveredOnce() = runTest {
        val viewModel = Counter()
        viewModel.onIntent("announce")
        viewModel.effects.test {
            assertEquals("done", awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun launchOnceIgnoresADoubleTap() {
        val viewModel = Counter()
        viewModel.onIntent("save")
        viewModel.onIntent("save")
        assertEquals(1, saves)
        gate.complete(Unit)
        viewModel.onIntent("save")
        assertEquals(2, saves)
    }
}
