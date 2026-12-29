package com.towalong.app.firebase

import com.towalong.app.data.ProfileRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentReference
import dev.gitlive.firebase.firestore.firestore
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

class FirebaseProfileRepository : ProfileRepository {
    // Cloud Storage needs a paid Firebase plan, so it waits until it is wanted.
    override val acceptsDocuments = false

    private fun userId(): String = Firebase.auth.currentUser?.uid ?: error("Not signed in")
    private fun user(uid: String): DocumentReference = Firebase.firestore.collection("users").document(uid)
    private fun company(uid: String): DocumentReference = Firebase.firestore.collection("companies").document(uid)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProfile(): Flow<Outcome<Profile>> = Firebase.auth.authStateChanged
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else profile(uid) }

    private fun profile(uid: String): Flow<Outcome<Profile>> = combine(
        documents(user(uid)).map { if (it.exists) it.data<UserDocument>() else null },
        documents(company(uid)).map { if (it.exists) it.data<CompanyDocument>() else null },
    ) { user, company -> Outcome.Success(profileOf(uid, user, company)) as Outcome<Profile> }
        .retryWhen { cause, _ ->
            emit(Outcome.Failure(cause.toAppError()))
            delay(RETRY)
            true
        }
        .distinctUntilChanged()

    /** "Not in the cache" is not "does not exist": without this an offline start would look like a new account. */
    private fun documents(reference: DocumentReference) = flow {
        emitAll(reference.snapshots(includeMetadataChanges = true).filterNot { !it.exists && it.metadata.isFromCache })
    }

    override suspend fun saveContact(name: String, phone: String, role: Role): Outcome<Unit> = attempt {
        val document = user(userId())
        if (document.get().exists) {
            document.update("name" to name.trim(), "phone" to phone.trim())
        } else {
            document.set(UserDocument(name.trim(), phone.trim(), role))
        }
    }

    override suspend fun applyAsProvider(businessName: String, truck: Truck): Outcome<Unit> = attempt {
        company(userId()).set(
            CompanyDocument(businessName.trim(), truck.type, truck.maxWeightKg, ProviderStatus.PENDING),
        ) { encodeDefaults = false }
    }

    override suspend fun uploadDocument(kind: DocumentKind, fileName: String, bytes: ByteArray): Outcome<Unit> =
        Outcome.Failure(AppError.Invalid("Uploading documents isn't available yet"))

    override suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit> = attempt {
        company(userId()).update(
            "availableName" to at?.name,
            "availableLat" to at?.location?.lat,
            "availableLng" to at?.location?.lng,
            "availableRadiusKm" to radiusKm,
        )
    }

    private companion object {
        val RETRY = 5.seconds
    }
}
