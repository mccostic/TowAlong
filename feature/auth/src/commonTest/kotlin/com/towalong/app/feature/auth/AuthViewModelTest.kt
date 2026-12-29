package com.towalong.app.feature.auth

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.Session
import com.towalong.app.model.Outcome
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

private class RecordingAuth : AuthRepository {
    val calls = mutableListOf<String>()
    override val session = emptyFlow<Session>()
    override suspend fun sendCode(phone: String) = record("send $phone")
    override suspend fun confirmCode(code: String) = record("confirm $code")
    override suspend fun signInWithGoogle() = record("google")
    override suspend fun signOut() = record("out")

    private fun record(call: String): Outcome<Unit> {
        calls += call
        return Outcome.Success(Unit)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val auth = RecordingAuth()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun theNumberIsSentInInternationalFormAndTheSixthDigitSignsIn() = runTest(dispatcher) {
        val model = AuthViewModel(auth)
        model.onIntent(AuthIntent.PhoneChanged("506 555 0123"))
        model.onIntent(AuthIntent.SendCode)
        runCurrent()
        assertEquals("+15065550123", model.state.value.sentTo)
        model.onIntent(AuthIntent.CodeChanged("123456"))
        advanceUntilIdle()
        assertEquals(listOf("send +15065550123", "confirm 123456"), auth.calls)
    }

    @Test
    fun anotherMessageCannotBeAskedForStraightAway() = runTest(dispatcher) {
        val model = AuthViewModel(auth)
        model.onIntent(AuthIntent.PhoneChanged("506 555 0123"))
        model.onIntent(AuthIntent.SendCode)
        runCurrent()
        model.onIntent(AuthIntent.Resend)
        runCurrent()
        assertEquals(1, auth.calls.size)
        advanceTimeBy(31_000)
        model.onIntent(AuthIntent.Resend)
        advanceUntilIdle()
        assertEquals(2, auth.calls.size)
    }

    @Test
    fun aDifferentNumberStartsOver() = runTest(dispatcher) {
        val model = AuthViewModel(auth)
        model.onIntent(AuthIntent.PhoneChanged("506 555 0123"))
        model.onIntent(AuthIntent.SendCode)
        runCurrent()
        model.onIntent(AuthIntent.ChangeNumber)
        assertNull(model.state.value.sentTo)
    }
}
