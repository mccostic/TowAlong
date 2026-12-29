package com.towalong.app.supabase

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Session
import com.towalong.app.data.TripRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.RoadNetwork
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Truck
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.OTP
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The real backend: every write is a database function, so the rules are enforced server-side. */
class SupabaseBackend(url: String, anonKey: String) :
    AuthRepository, ProfileRepository, TripRepository, JobRepository {

    private val client: SupabaseClient = createSupabaseClient(url, anonKey) {
        install(Auth)
        install(Postgrest)
        install(Realtime)
        install(Storage)
    }

    /** Fires after our own writes, so screens update even when the live socket is down. */
    private val written = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    override val session: Flow<Session> = client.auth.sessionStatus.map { status ->
        when (status) {
            is SessionStatus.Initializing -> Session.Loading
            is SessionStatus.Authenticated -> status.session.user?.id?.let(Session::SignedIn)
            is SessionStatus.NotAuthenticated -> Session.SignedOut
            // Still signed in as far as we know; calls will report the network problem.
            is SessionStatus.RefreshFailure -> null
        }
    }.filterNotNull().distinctUntilChanged()

    override suspend fun sendCode(email: String): Outcome<Unit> = attempt {
        client.auth.signInWith(OTP) { this.email = email.trim() }
    }

    override suspend fun verifyCode(email: String, code: String): Outcome<Unit> = attempt {
        client.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = email.trim(), token = code.trim())
    }

    override suspend fun signOut(): Outcome<Unit> = attempt { client.auth.signOut() }

    override fun observeProfile(): Flow<Outcome<Profile>> = live("providers", "profiles") {
        client.postgrest.rpc("my_profile").decodeAs<ProfileRow>().toModel()
    }

    override suspend fun saveContact(name: String, phone: String) = call("save_contact") {
        put("p_name", name)
        put("p_phone", phone)
    }

    override suspend fun applyAsProvider(businessName: String, truck: Truck) = call("apply_as_provider") {
        put("p_business_name", businessName)
        put("p_truck_type", truck.type.name)
        put("p_max_weight_kg", truck.maxWeightKg)
    }

    override suspend fun uploadDocument(kind: DocumentKind, fileName: String, bytes: ByteArray): Outcome<Unit> = attempt {
        val userId = client.auth.currentUserOrNull()?.id ?: error("Not signed in")
        val extension = fileName.substringAfterLast('.', "bin").lowercase()
        val path = "$userId/${kind.name.lowercase()}.$extension"
        client.storage.from("provider-documents").upload(path, bytes) { upsert = true }
        client.postgrest.rpc(
            "record_document",
            buildJsonObject {
                put("p_kind", kind.name)
                put("p_path", path)
            },
        )
        written.tryEmit(Unit)
    }

    override suspend fun setAvailability(at: Place?, radiusKm: Int) = call("set_availability") {
        put("p_name", at?.name)
        put("p_lat", at?.location?.lat)
        put("p_lng", at?.location?.lng)
        put("p_radius_km", radiusKm)
    }

    override fun observeMyTrips(): Flow<Outcome<List<Trip>>> = live("trips") {
        client.postgrest.rpc("my_trips").decodeList<TripRow>().map { it.toModel() }
    }

    override fun observeHeadingOut(): Flow<Outcome<List<Trip>>> = live("trips") {
        client.postgrest.rpc("open_trips").decodeList<TripRow>().map { it.toModel() }
    }

    override suspend fun post(draft: TripDraft) = call("post_trip") {
        put("p_origin_name", draft.origin.name)
        put("p_destination_name", draft.destination.name)
        put("p_route", routeJson(draft.origin, draft.destination))
        put("p_price_cad", draft.priceCad)
    }

    override suspend fun withdraw(tripId: String) = call("withdraw_trip") { put("p_trip_id", tripId) }

    override suspend fun findMatches(request: TowRequest): Outcome<List<TripMatch>> = attempt {
        client.postgrest.rpc(
            "match_trips",
            buildJsonObject {
                put("p_pickup_lat", request.pickup.location.lat)
                put("p_pickup_lng", request.pickup.location.lng)
                put("p_dropoff_lat", request.dropoff.location.lat)
                put("p_dropoff_lng", request.dropoff.location.lng)
                put("p_vehicle_class", request.vehicle.vehicleClass.name)
                put("p_weight_kg", request.vehicle.weightKg)
                put("p_rolls", request.vehicle.rolls)
                put("p_scheduled_for", request.scheduledFor?.toString())
            },
        ).decodeList<TripRow>().map { it.toMatch() }
    }

    override fun observeMyJobs(): Flow<Outcome<List<Job>>> = live("jobs") {
        client.postgrest.rpc("my_jobs").decodeList<JobRow>().map { it.toModel() }
    }

    override fun observeNearbyJobs(): Flow<Outcome<List<Job>>> = live("jobs", "providers") {
        client.postgrest.rpc("nearby_jobs").decodeList<JobRow>().map { it.toModel() }
    }

    override suspend fun request(request: TowRequest, match: TripMatch?): Outcome<Job> = attempt {
        client.postgrest.rpc(
            "request_job",
            buildJsonObject {
                put("p_pickup_name", request.pickup.name)
                put("p_pickup_lat", request.pickup.location.lat)
                put("p_pickup_lng", request.pickup.location.lng)
                put("p_dropoff_name", request.dropoff.name)
                put("p_dropoff_lat", request.dropoff.location.lat)
                put("p_dropoff_lng", request.dropoff.location.lng)
                put("p_vehicle_description", request.vehicle.description)
                put("p_vehicle_class", request.vehicle.vehicleClass.name)
                put("p_weight_kg", request.vehicle.weightKg)
                put("p_rolls", request.vehicle.rolls)
                put("p_note", request.note)
                put("p_scheduled_for", request.scheduledFor?.toString())
                put("p_trip_id", match?.trip?.id)
            },
        ).decodeAs<JobRow>().toModel().also { written.tryEmit(Unit) }
    }

    override suspend fun accept(jobId: String) = call("accept_job") { put("p_job_id", jobId) }

    override suspend fun decline(jobId: String) = call("decline_job") { put("p_job_id", jobId) }

    override suspend fun advance(jobId: String, to: JobStatus) = call("advance_job") {
        put("p_job_id", jobId)
        put("p_to", to.name)
    }

    override suspend fun cancel(jobId: String) = call("cancel_job") { put("p_job_id", jobId) }

    override suspend fun rate(jobId: String, stars: Int) = call("rate_job") {
        put("p_job_id", jobId)
        put("p_stars", stars)
    }

    private suspend fun call(function: String, parameters: JsonObjectBuilder.() -> Unit): Outcome<Unit> =
        attempt<Unit> { client.postgrest.rpc(function, buildJsonObject(parameters)) }
            // Also after a failure: a conflict means what we are showing is out of date.
            .also { written.tryEmit(Unit) }

    /**
     * Loads once, then reloads when the database says one of [tables] changed. The slow tick covers
     * changes we are no longer allowed to see, such as another truck taking an open job.
     */
    private fun <T> live(vararg tables: String, load: suspend () -> T): Flow<Outcome<T>> = channelFlow {
        suspend fun reload() = send(attempt { load() })

        val channel = client.channel("live-${tables.joinToString("-")}-${Random.nextInt()}")
        tables.forEach { name ->
            val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") { table = name }
            launch { changes.collect { reload() } }
        }
        launch { written.collect { reload() } }
        reload()
        // Live updates are a bonus: if the socket fails, the tick below still refreshes.
        attempt { channel.subscribe() }
        try {
            while (true) {
                delay(REFRESH)
                reload()
            }
        } finally {
            // We are being cancelled here; leaving the channel still has to happen.
            withContext(NonCancellable) { client.realtime.removeChannel(channel) }
        }
    }.distinctUntilChanged()

    private fun routeJson(from: Place, to: Place): JsonArray = buildJsonArray {
        RoadNetwork.route(from, to).forEach { point ->
            add(JsonArray(listOf(JsonPrimitive(point.lat), JsonPrimitive(point.lng))))
        }
    }

    private companion object {
        val REFRESH = 30.seconds
    }
}

internal val errorForStatus: (Int, String?) -> AppError = { status, message ->
    when (status) {
        401 -> AppError.SignedOut
        403 -> AppError.NotAllowed
        409 -> AppError.Conflict
        400, 422, 429 -> AppError.Invalid(message ?: "That request was not accepted")
        else -> AppError.Unexpected(message)
    }
}
