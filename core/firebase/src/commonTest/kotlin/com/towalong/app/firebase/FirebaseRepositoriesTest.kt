package com.towalong.app.firebase

import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.TruckType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

internal class FakeAuth(uid: String? = null) : AuthSdk {
    override val userId = MutableStateFlow(uid)
    override val currentUserId: String? get() = userId.value
    var failure: AuthProblem? = null
    var closesGoogleChooser = false
    override var knownName: String? = null
    override var knownPhone: String? = null

    override suspend fun sendCode(phone: String) {
        knownPhone = phone
    }

    override suspend fun confirmCode(code: String) {
        failure?.let { throw FirebaseFailure(it.error) }
        userId.value = "uid-1"
    }

    override suspend fun signInWithGoogle(): Boolean {
        if (closesGoogleChooser) return false
        userId.value = "uid-1"
        return true
    }

    override suspend fun signOut() {
        userId.value = null
    }
}

internal class FakeDocuments : DocumentSdk {
    val stored = MutableStateFlow(emptyMap<String, Map<String, Any?>>())
    var refusesReads = false
    var reads = 0

    override fun observe(path: String): Flow<Map<String, Any?>?> = stored.map { it[path] }.onStart {
        reads++
        if (refusesReads) throw FirebaseFailure(AppError.NotAllowed)
    }
    override suspend fun get(path: String) = stored.value[path]
    var unacknowledged = false

    override suspend fun set(path: String, data: Map<String, Any?>) {
        stored.value += path to data
        // Like Firestore offline: stored locally, but the call does not return.
        if (unacknowledged) awaitCancellation()
    }

    override suspend fun update(path: String, data: Map<String, Any?>) {
        if (refusesWrites) throw FirebaseFailure(AppError.NotAllowed)
        stored.value += path to (stored.value.getValue(path) + data)
    }

    override suspend fun delete(path: String) {
        stored.value -= path
    }

    var refusesWrites = false

    override fun observeWhere(collection: String, equals: Map<String, Any>, among: Pair<String, List<Any>>?, between: Between?) =
        stored.map { all ->
            all.filterKeys { it.substringBeforeLast('/') == collection }
                .filterValues { data -> equals.all { (field, value) -> data[field] == value } }
                .filterValues { data -> among == null || data[among.first] in among.second }
                .filterValues { data -> between == null || (data[between.field] as Number).toLong() in between.from..<between.until }
                .mapKeys { it.key.substringAfterLast('/') }
        }

    override suspend fun write(writes: List<Write>) {
        if (refusesWrites) throw FirebaseFailure(AppError.NotAllowed)
        writes.forEach { if (it is Write.Set) set(it.path, it.data) else update(it.path, it.data) }
    }
}

internal class FakeFiles : FileSdk {
    val uploaded = mutableMapOf<String, String>()
    private val contents = mutableMapOf<String, ByteArray>()
    var failsOn: String? = null

    override suspend fun upload(path: String, bytes: ByteArray, contentType: String) {
        if (path.endsWith(failsOn ?: "-")) throw FirebaseFailure(AppError.Network)
        uploaded[path] = contentType
        contents[path] = bytes
    }

    override suspend fun download(path: String, maxBytes: Int): ByteArray = contents[path] ?: throw FirebaseFailure(AppError.NotAllowed)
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
    private val files = FakeFiles()
    private val profiles = FirebaseProfileRepository(auth, documents, files, Telemetry.None)

    private val papers = DocumentKind.entries.associateWith { DocumentFile("scan.JPG", byteArrayOf(1)) }

    private suspend fun apply(with: Map<DocumentKind, DocumentFile> = papers) =
        profiles.applyAsProvider("Bo Towing", Truck(TruckType.FLATBED, 3500), with)

    @Test
    fun aCompanyIsSentForReviewWithEveryDocumentUploaded() = runTest {
        accounts.confirmCode("123456")
        profiles.saveContact("Bo", "5065550124", Role.TOWING_COMPANY)
        assertEquals(Outcome.Success(Unit), apply())
        assertEquals("image/jpeg", files.uploaded["companies/uid-1/INSURANCE"])
        assertEquals(3, files.uploaded.size)
        assertEquals(ProviderStatus.PENDING, profile().providerStatus)
        assertEquals(false, profile().provider?.mustApply)
    }

    @Test
    fun aCompanyKeepsItsFirstName() = runTest {
        accounts.confirmCode("123456")
        apply()
        profiles.applyAsProvider("Another Name", Truck(TruckType.FLATBED, 3500), papers)
        assertEquals("Bo Towing", profile().provider?.businessName)
    }

    @Test
    fun nothingIsSentForReviewUnlessEveryDocumentGetsThere() = runTest {
        accounts.confirmCode("123456")
        assertEquals(Outcome.Failure(AppError.Invalid(Problem.MISSING_DOCUMENTS)), apply(papers - DocumentKind.INSURANCE))
        val wrong = papers + (DocumentKind.INSURANCE to DocumentFile("notes.txt", byteArrayOf(1)))
        assertEquals(Outcome.Failure(AppError.Invalid(Problem.NOT_A_PHOTO_OR_PDF)), apply(wrong))
        val large = papers + (DocumentKind.INSURANCE to DocumentFile("scan.pdf", ByteArray(DocumentFile.MAX_BYTES + 1)))
        assertEquals(Outcome.Failure(AppError.Invalid(Problem.FILE_TOO_BIG)), apply(large))
        files.failsOn = "INSURANCE"
        assertEquals(Outcome.Failure(AppError.Network), apply())
        assertNull(documents.stored.value["companies/uid-1"])
    }

    private suspend fun profile() = (profiles.observeProfile().first() as Outcome.Success).value

    @Test
    fun theRoleIsRecordedOnlyTheFirstTime() = runTest {
        accounts.confirmCode("123456")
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
        auth.failure = AuthProblem.WRONG_CODE
        assertEquals(Outcome.Failure(AppError.Invalid(Problem.WRONG_CODE)), accounts.confirmCode("000000"))
    }

    @Test
    fun closingTheGoogleChooserIsNotAnError() = runTest {
        auth.closesGoogleChooser = true
        assertEquals(Outcome.Success(Unit), accounts.signInWithGoogle())
        assertNull(auth.currentUserId)
    }

    @Test
    fun aNewAccountIsPrefilledWithTheVerifiedNumber() = runTest {
        accounts.sendCode("+15065550123")
        accounts.confirmCode("123456")
        assertEquals("+15065550123", profile().phone)
        assertNull(profile().role)
    }

    @Test
    fun aPhoneIsRegisteredWhileSignedInAndForgottenOnSignOut() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { devices.keepRegistered(flowOf("en")) }
        accounts.confirmCode("123456")
        assertEquals(mapOf("platform" to "ANDROID", "language" to "en"), documents.stored.value["users/uid-1/devices/token-1"])
        accounts.signOut()
        assertNull(documents.stored.value["users/uid-1/devices/token-1"])
    }

    @Test
    fun aRegistrationStillOnItsWayIsRemovedOnSignOutToo() = runTest {
        documents.unacknowledged = true
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { devices.keepRegistered(flowOf("en")) }
        accounts.confirmCode("123456")
        accounts.signOut()
        assertNull(documents.stored.value["users/uid-1/devices/token-1"])
    }
}
