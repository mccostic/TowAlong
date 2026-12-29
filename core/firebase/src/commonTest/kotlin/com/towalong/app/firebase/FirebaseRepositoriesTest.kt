package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.Outcome
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

private class FakeAuth(uid: String? = null) : AuthSdk {
    override val userId = MutableStateFlow(uid)
    override val currentUserId: String? get() = userId.value
    var failure: AuthProblem? = null

    override suspend fun signUp(email: String, password: String) = signIn(email, password)
    override suspend fun signIn(email: String, password: String) {
        failure?.let { throw FirebaseFailure(it.error) }
        userId.value = "uid-1"
    }

    override suspend fun sendPasswordReset(email: String) = Unit
    override fun signOut() {
        userId.value = null
    }
}

private class FakeDocuments : DocumentSdk {
    val stored = MutableStateFlow(emptyMap<String, Map<String, Any?>>())
    override fun observe(path: String): Flow<Map<String, Any?>?> = stored.map { it[path] }
    override suspend fun get(path: String) = stored.value[path]
    var unacknowledged = false

    override suspend fun set(path: String, data: Map<String, Any?>) {
        stored.value += path to data
        // Like Firestore offline: stored locally, but the call does not return.
        if (unacknowledged) awaitCancellation()
    }

    override suspend fun update(path: String, data: Map<String, Any?>) {
        stored.value += path to (stored.value.getValue(path) + data)
    }

    override suspend fun delete(path: String) {
        stored.value -= path
    }
}

private class FakeMessaging : MessagingSdk {
    override val tokens = MutableStateFlow("token-1")
    override val platform = "ANDROID"
}

@OptIn(ExperimentalCoroutinesApi::class)
class FirebaseRepositoriesTest {
    private val auth = FakeAuth()
    private val documents = FakeDocuments()
    private val devices = DeviceRegistry(auth, documents, FakeMessaging(), Telemetry.None)
    private val accounts = FirebaseAuthRepository(auth, Telemetry.None, devices)
    private val profiles = FirebaseProfileRepository(auth, documents, Telemetry.None)

    private suspend fun profile() = (profiles.observeProfile().first() as Outcome.Success).value

    @Test
    fun theRoleIsRecordedOnlyTheFirstTime() = runTest {
        accounts.signUp("a@example.com", "secret123")
        profiles.saveContact("Bo", "5065550124", Role.TOWING_COMPANY)
        profiles.saveContact("Bo B", "5065550999", Role.CUSTOMER)
        assertEquals(Role.TOWING_COMPANY, profile().role)
        assertEquals("Bo B", profile().name)
    }

    @Test
    fun anUnrecognisedCompanyStatusIsNotTreatedAsApproved() {
        val company = mapOf("businessName" to "X", "status" to "SUPER", "maxWeightKg" to 3500L)
        assertEquals(ProviderStatus.PENDING, profileOf("u", null, company).providerStatus)
        assertEquals(3500, profileOf("u", null, company).provider?.truck?.maxWeightKg)
        assertNull(profileOf("u", null, null).role)
    }

    @Test
    fun sdkErrorsReachTheScreenAsValues() = runTest {
        auth.failure = AuthProblem.WRONG_CREDENTIALS
        assertEquals(
            Outcome.Failure(AppError.Invalid("Wrong email or password")),
            accounts.signIn("a@example.com", "nope"),
        )
    }

    @Test
    fun aPhoneIsRegisteredWhileSignedInAndForgottenOnSignOut() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { devices.keepRegistered() }
        accounts.signIn("a@example.com", "secret123")
        assertEquals(mapOf("platform" to "ANDROID"), documents.stored.value["users/uid-1/devices/token-1"])
        accounts.signOut()
        assertNull(documents.stored.value["users/uid-1/devices/token-1"])
    }

    @Test
    fun aRegistrationStillOnItsWayIsRemovedOnSignOutToo() = runTest {
        documents.unacknowledged = true
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { devices.keepRegistered() }
        accounts.signIn("a@example.com", "secret123")
        accounts.signOut()
        assertNull(documents.stored.value["users/uid-1/devices/token-1"])
    }
}
