package com.towalong.app.firebase

import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.retryWhen

internal class FirebaseProfileRepository(
    private val auth: AuthSdk,
    private val documents: DocumentSdk,
    private val telemetry: Telemetry,
) : ProfileRepository {
    // Cloud Storage needs a paid Firebase plan, so it waits until it is wanted.
    override val acceptsDocuments = false

    private fun userId(): String = auth.currentUserId ?: throw FirebaseFailure(AppError.NotAllowed)
    private fun user(uid: String) = "users/$uid"
    private fun company(uid: String) = "companies/$uid"

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProfile(): Flow<Outcome<Profile>> = auth.userId
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else profile(uid) }

    private fun profile(uid: String): Flow<Outcome<Profile>> =
        combine(documents.observe(user(uid)), documents.observe(company(uid))) { user, company ->
            Outcome.Success(profileOf(uid, user, company, auth.knownName, auth.knownPhone)) as Outcome<Profile>
        }
            .retryWhen { cause, _ ->
                emit(Outcome.Failure(telemetry.report(cause)))
                delay(RETRY)
                true
            }
            .distinctUntilChanged()

    override suspend fun saveContact(name: String, phone: String, role: Role): Outcome<Unit> = telemetry.attempt {
        val path = user(userId())
        val contact = mapOf("name" to name.trim(), "phone" to phone.trim())
        if (documents.get(path) != null) {
            documents.update(path, contact)
        } else {
            documents.set(path, contact + ("role" to role.name))
            telemetry.event("account_set_up", mapOf("role" to role.name))
        }
    }

    override suspend fun applyAsProvider(businessName: String, truck: Truck): Outcome<Unit> = telemetry.attempt {
        documents.set(
            company(userId()),
            mapOf(
                "businessName" to businessName.trim(),
                "truckType" to truck.type.name,
                "maxWeightKg" to truck.maxWeightKg,
                "status" to ProviderStatus.PENDING.name,
            ),
        )
        telemetry.event("company_applied")
    }

    override suspend fun uploadDocument(kind: DocumentKind, fileName: String, bytes: ByteArray): Outcome<Unit> =
        Outcome.Failure(AppError.Invalid("Uploading documents isn't available yet"))

    override suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit> = telemetry.attempt {
        documents.update(
            company(userId()),
            mapOf(
                "availableName" to at?.name,
                "availableLat" to at?.location?.lat,
                "availableLng" to at?.location?.lng,
                "availableRadiusKm" to radiusKm,
            ),
        )
    }

    private companion object {
        val RETRY = 5.seconds
    }
}
