package com.towalong.app.feature.jobs

import com.towalong.app.model.AppError
import com.towalong.app.model.Availability
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Place
import com.towalong.app.model.Quote
import com.towalong.app.model.Rating
import com.towalong.app.model.Stop
import com.towalong.app.model.inOrderOf
import com.towalong.app.model.stops

data class JobsState(
    /** Open jobs are to be shown as a map. */
    val onMap: Boolean = false,
    val jobs: List<Job>? = null,
    /** Whether the company may take jobs; until then there are none to offer it. */
    val approved: Boolean = false,
    val availability: Availability = Availability.AVAILABLE,
    /** Open jobs around where a company said it is. Null while loading. */
    val nearby: List<Job>? = null,
    /** Where that is; null if it hasn't said. */
    val at: Place? = null,
    val error: AppError? = null,
    /** The signed-in company. */
    val me: String = "",
    /** With vehicles on board, what is offered is what is on their way. */
    val carrying: Boolean = false,
    /** Where the truck is, as far as a job it is out on has been told. */
    val truckAt: LatLng? = null,
    /** The order of stops worked out by road, once it has been. */
    val planned: List<String> = emptyList(),
    /** The stops as a map rather than a list. */
    val stopsOnMap: Boolean = true,
) {
    /** Where to go and in what order, once there is more than one job in hand. */
    val stops: List<Stop>
        get() = jobs.orEmpty().takeIf { found ->
            found.count { it.keepsBusy(me) } > 1
        }?.let { stops(me, it, truckAt).inOrderOf(planned) }.orEmpty()

    /** Customers waiting on this truck in particular: nobody else can take these until it declines. */
    val bookings: List<Job> get() = jobs.orEmpty().filter { it.status == JobStatus.OPEN && it.offeredTo == me }
}

sealed interface JobsMutation {
    data class Shown(val onMap: Boolean) : JobsMutation
    data class Loaded(val jobs: List<Job>) : JobsMutation
    data class TruckMoved(val at: LatLng?) : JobsMutation
    data class Planned(val order: List<String>) : JobsMutation
    data class StopsShown(val onMap: Boolean) : JobsMutation
    data class NearbyLoaded(val jobs: List<Job>) : JobsMutation
    data class Located(
        val at: Place?,
        val approved: Boolean,
        val availability: Availability,
        val me: String,
        val carrying: Boolean = false,
    ) : JobsMutation
    data class Failed(val error: AppError) : JobsMutation
}

data class JobDetailState(
    val userId: String = "",
    val job: Job? = null,
    /** Where the truck is, while it is out on the job. */
    val truck: LatLng? = null,
    /** The request made to replace this one once it expired. */
    val replacement: Job? = null,
    /** This company has turned the booking down, so there is nothing here for it any more. */
    val declined: Boolean = false,
    /** The stars of the company on the job, for its customer. Null until known. */
    val companyRating: Rating? = null,
    /** Whether the company looking could take a job now. */
    val availability: Availability = Availability.AVAILABLE,
    /** What the company looking has offered to do the job for. */
    val myQuote: Quote? = null,
    /** Its quote as it stands in the form, until sent. */
    val price: String = "",
    val note: String = "",
    /** Every company's quote, for the customer, cheapest first; and what customers have made of each. */
    val quotes: List<Quote> = emptyList(),
    val quoteRatings: Map<String, Rating> = emptyMap(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val error: AppError? = null,
    /** The job's pictures by their path, as they arrive. */
    val pictures: Map<String, ByteArray> = emptyMap(),
    /** Paths whose picture could not be fetched. */
    val missing: Set<String> = emptySet(),
    /** The driver's delivery picture, taken but not yet sent. */
    val proof: DocumentFile? = null,
) {
    val isCustomer: Boolean get() = job?.customerId == userId
    val isAssignedProvider: Boolean get() = job?.providerId == userId

    /** Whether there is a price to send, that differs from what was sent. */
    val canQuote: Boolean
        get() {
            val asked = price.toIntOrNull()
            return availability == Availability.AVAILABLE && asked != null && asked in Quote.PRICE_CAD &&
                (asked != myQuote?.priceCad || note.trim() != myQuote.note)
        }
}

sealed interface JobDetailIntent {
    data class PriceChanged(val value: String) : JobDetailIntent
    data class NoteChanged(val value: String) : JobDetailIntent
    data object SendQuote : JobDetailIntent
    data object WithdrawQuote : JobDetailIntent
    data class AcceptQuote(val quote: Quote) : JobDetailIntent
    data object Decline : JobDetailIntent
    data object SendToAnyTruck : JobDetailIntent
    data object Advance : JobDetailIntent
    data object Cancel : JobDetailIntent
    data class Rate(val stars: Int) : JobDetailIntent
    data class TakeProof(val photo: DocumentFile) : JobDetailIntent
    data object Deliver : JobDetailIntent
    data object DismissError : JobDetailIntent
}

sealed interface JobDetailMutation {
    data class Availability(val value: com.towalong.app.model.Availability) : JobDetailMutation
    data class TruckMoved(val at: LatLng?) : JobDetailMutation
    data class MyQuote(val quote: Quote?) : JobDetailMutation
    data class Price(val value: String) : JobDetailMutation
    data class Note(val value: String) : JobDetailMutation
    data class Quotes(val quotes: List<Quote>) : JobDetailMutation
    data class QuoteRated(val providerId: String, val rating: Rating) : JobDetailMutation
    data class Rated(val rating: Rating) : JobDetailMutation
    data class Loaded(val userId: String, val job: Job?, val replacement: Job? = null) : JobDetailMutation
    data class Picture(val path: String, val bytes: ByteArray) : JobDetailMutation
    data class PictureMissing(val path: String) : JobDetailMutation
    data class Proof(val photo: DocumentFile) : JobDetailMutation
    data object Working : JobDetailMutation
    data object ErrorSeen : JobDetailMutation
    data object Done : JobDetailMutation
    data object Declined : JobDetailMutation
    data class Failed(val error: AppError) : JobDetailMutation
}
