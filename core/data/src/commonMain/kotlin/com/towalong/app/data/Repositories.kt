package com.towalong.app.data

import com.towalong.app.model.DocumentFile
import com.towalong.app.model.DocumentKind
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.Place
import com.towalong.app.model.Profile
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.Role
import com.towalong.app.model.TowRequest
import com.towalong.app.model.Trip
import com.towalong.app.model.TripDraft
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Truck
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

sealed interface Session {
    data object Loading : Session
    data object SignedOut : Session
    data class SignedIn(val userId: String) : Session
}

/** Sign-in by text message or with Google. The session survives restarts until [signOut]. */
interface AuthRepository {
    val session: Flow<Session>

    /** [phone] is E.164. Some Android phones read the message themselves and are signed in at once. */
    suspend fun sendCode(phone: String): Outcome<Unit>

    /** The code from the message sent by the last [sendCode]. */
    suspend fun confirmCode(code: String): Outcome<Unit>

    /** Shows Google's account chooser. Closing it succeeds and leaves the session as it was. */
    suspend fun signInWithGoogle(): Outcome<Unit>

    suspend fun signOut(): Outcome<Unit>
}

interface ProfileRepository {
    /** The signed-in user's profile, re-emitted whenever it changes. */
    fun observeProfile(): Flow<Outcome<Profile>>

    /** [role] is recorded the first time and ignored after that. */
    suspend fun saveContact(name: String, phone: String, role: Role): Outcome<Unit>

    /**
     * Sends the company for review, with every one of [DocumentKind]; a person approves it outside the app.
     * Also how one that was turned down tries again.
     */
    suspend fun applyAsProvider(businessName: String, truck: Truck, documents: Map<DocumentKind, DocumentFile>): Outcome<Unit>

    /** A null [at] stops "nearby now" jobs. */
    suspend fun setAvailability(at: Place?, radiusKm: Int): Outcome<Unit>

    /** Says whether the company is available. Going off takes its listing down. */
    suspend fun setTakingWork(taking: Boolean): Outcome<Unit>

    /** Changes what a registered company drives, on its listing too if it has one. */
    suspend fun setTruck(truck: Truck): Outcome<Unit>
}

interface TripRepository {
    /** The signed-in provider's current listing, gone once the truck should have arrived. */
    fun observeMyTrips(): Flow<Outcome<List<Trip>>>

    /** Lists the truck, replacing any listing it already has. */
    suspend fun post(draft: TripDraft): Outcome<Unit>
    suspend fun withdraw(tripId: String): Outcome<Unit>

    /** Trips that can take [request], best first, sent again as trucks list themselves and stop. */
    fun observeMatches(request: TowRequest): Flow<Outcome<List<TripMatch>>>
}

interface JobRepository {
    /**
     * Jobs not yet over where the signed-in user is the customer, the assigned provider or the booked provider.
     * One that has just run out of time is among them, as expired.
     */
    fun observeMyJobs(): Flow<Outcome<List<Job>>>

    /** The finished jobs the signed-in user asked for or took, of those asked for from [from] up to [until]. */
    fun observeHistory(from: Instant, until: Instant): Flow<Outcome<List<Job>>>

    /** One job, finished or not; null if there is none. */
    fun observeJob(jobId: String): Flow<Outcome<Job?>>

    /** The request the customer made to ask again for [jobId], if any. */
    fun observeRepeatOf(jobId: String): Flow<Outcome<Job?>>

    /** Open jobs an available, approved provider could take right now. */
    fun observeNearbyJobs(): Flow<Outcome<List<Job>>>

    /**
     * With a [match] the job goes to that truck only; without one every suitable truck nearby sees it.
     * [photos] has one list for each of the request's vehicles, in order, or is empty.
     */
    suspend fun request(request: TowRequest, match: TripMatch?, photos: List<List<DocumentFile>> = emptyList()): Outcome<Job>

    /** Offers to tow an open job for [priceCad], replacing any quote already sent for it. */
    suspend fun quote(jobId: String, priceCad: Int, note: String): Outcome<Unit>

    suspend fun withdrawQuote(jobId: String): Outcome<Unit>

    /** The signed-in truck's own quote for a job; null if it hasn't sent one. */
    fun observeMyQuote(jobId: String): Flow<Outcome<Quote?>>

    /** Every truck's quote for one of the customer's jobs, cheapest first. */
    fun observeQuotes(jobId: String): Flow<Outcome<List<Quote>>>

    /**
     * The customer takes a quote, which gives that truck the job. [com.towalong.app.model.AppError.Conflict] if
     * the price has changed since, or the truck can no longer take it.
     */
    suspend fun acceptQuote(jobId: String, quote: Quote): Outcome<Unit>

    /** The booked provider turns it down; the customer is told and chooses what next. */
    suspend fun decline(jobId: String): Outcome<Unit>

    /** The customer offers a booking, declined or unanswered, to every suitable truck nearby. */
    suspend fun sendToAnyTruck(jobId: String): Outcome<Unit>

    /** The steps before delivery; [deliver] is the last one. */
    suspend fun advance(jobId: String, to: JobStatus): Outcome<Unit>

    /** Records that one of the customer's requests ran out of time with no truck. */
    suspend fun expire(jobId: String): Outcome<Unit>

    /** Where the truck on a job is, as its driver's phone last reported. Null until it has. */
    fun observeTruck(jobId: String): Flow<LatLng?>

    /** Reports where the truck is, to the customer of the job it is out on. */
    suspend fun shareTruck(jobId: String, at: LatLng): Outcome<Unit>

    /**
     * Says in what order this truck means to make its stops, as `Stop.key`s, so that each customer can be told
     * how many come before theirs.
     */
    suspend fun publishStops(order: List<String>): Outcome<Unit>

    /** Marks a loaded vehicle delivered, with a picture of it where it was left. */
    suspend fun deliver(jobId: String, photo: DocumentFile): Outcome<Unit>

    /** A picture from [Job.photos] or [Job.deliveryPhoto]. */
    suspend fun photo(path: String): Outcome<ByteArray>
    suspend fun cancel(jobId: String): Outcome<Unit>
    suspend fun rate(jobId: String, stars: Int): Outcome<Unit>

    /** A company's stars from all its customers, again as more come in. */
    fun observeRating(providerId: String): Flow<Rating>
}
