package com.towalong.app.firebase

import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Telemetry
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Problem
import com.towalong.app.model.Profile
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Role
import com.towalong.app.model.Truck
import com.towalong.app.model.townOrName
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest

internal class FirebaseProfileRepository(
    private val auth: AuthSdk,
    private val documents: DocumentSdk,
    private val files: FileSdk,
    private val telemetry: Telemetry,
) : ProfileRepository {
    private fun userId(): String = auth.currentUserId ?: throw FirebaseFailure(AppError.NotAllowed)
    private fun user(uid: String) = "users/$uid"
    private fun company(uid: String) = "companies/$uid"

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeProfile(): Flow<Outcome<Profile>> = auth.userId
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) emptyFlow() else profile(uid) }

    private fun profile(uid: String): Flow<Outcome<Profile>> =
        combine(documents.observe(user(uid)), documents.observe(company(uid))) { user, company ->
            profileOf(uid, user, company, auth.knownName, auth.knownPhone)
        }.outcomes(telemetry)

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

    override suspend fun applyAsProvider(businessName: String, truck: Truck, documents: Map<DocumentKind, DocumentFile>): Outcome<Unit> {
        if (!documents.keys.containsAll(DocumentKind.entries)) {
            return Outcome.Failure(AppError.Invalid(Problem.MISSING_DOCUMENTS))
        }
        documents.values.firstNotNullOfOrNull { it.problem }?.let { return Outcome.Failure(AppError.Invalid(it)) }
        return telemetry.attempt(UPLOADING) {
            val uid = userId()
            // A company keeps the name it first registered with.
            val name = this.documents.get(company(uid))?.get("businessName") as? String ?: businessName.trim()
            // The files first: an application must never be up for review without them.
            val paths = documents.entries.associate { (kind, file) ->
                val path = "${company(uid)}/${kind.name}"
                files.upload(path, file.bytes, file.contentType!!)
                kind.name to path
            }
            this.documents.set(
                company(uid),
                mapOf(
                    "businessName" to name,
                    "truckType" to truck.type.name,
                    "maxWeightKg" to truck.maxWeightKg,
                    "status" to ProviderStatus.PENDING.name,
                    "documents" to paths,
                ),
            )
            telemetry.event("company_applied")
        }
    }

    override suspend fun setTakingWork(taking: Boolean): Outcome<Unit> = telemetry.attempt {
        val uid = userId()
        // The listing first: if the second write fails, the truck is hidden rather than wrongly shown.
        if (!taking) documents.delete("trips/$uid")
        documents.update(company(uid), mapOf("takingWork" to taking))
    }

    override suspend fun setTruck(truck: Truck): Outcome<Unit> = telemetry.attempt {
        val uid = userId()
        val fields = mapOf("truckType" to truck.type.name, "maxWeightKg" to truck.maxWeightKg)
        // Customers match against the listing, so the two change together.
        val listing = "trips/$uid".takeIf { documents.get(it) != null }
        documents.write(listOfNotNull(company(uid), listing).map { Write.Update(it, fields) })
    }

    override suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit> = telemetry.attempt {
        documents.update(
            company(userId()),
            mapOf(
                // Where to look is called by its town, not by an address.
                "availableName" to at?.townOrName,
                "availableLat" to at?.location?.lat,
                "availableLng" to at?.location?.lng,
                "availableRadiusKm" to radiusKm,
            ),
        )
    }

    private companion object {
        /** Three photos on a slow connection. */
        val UPLOADING = 5.minutes
    }
}
