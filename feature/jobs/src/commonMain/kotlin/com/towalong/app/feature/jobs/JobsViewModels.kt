package com.towalong.app.feature.jobs

import com.towalong.app.data.AuthRepository
import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ProfileRepository
import com.towalong.app.data.Session
import com.towalong.app.data.ViewSettings
import com.towalong.app.maps.RoutePlanner
import com.towalong.app.model.AppError
import com.towalong.app.model.Availability
import com.towalong.app.model.JobStatus
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.ProviderStatus
import com.towalong.app.model.Quote
import com.towalong.app.model.distanceKmTo
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull

class JobsViewModel(
    jobs: JobRepository,
    profiles: ProfileRepository,
    views: ViewSettings,
    location: DeviceLocation,
    planner: RoutePlanner,
) : MviViewModel<Nothing, JobsMutation, JobsState, Nothing>(JobsState(onMap = views.jobsOnMap.value, stopsOnMap = views.stopsOnMap.value)) {

    init {
        // Chosen on the Settings tab.
        launch { views.jobsOnMap.collect { mutate(JobsMutation.Shown(it)) } }
        launch { views.stopsOnMap.collect { mutate(JobsMutation.StopsShown(it)) } }
        launch {
            jobs.observeMyJobs().collect { mutate(it.fold(JobsMutation::Loaded, JobsMutation::Failed)) }
        }
        launch {
            // With several jobs in hand the stops are ordered by road from where the truck is, which this phone
            // is on, and ordered again as it moves.
            combine(profiles.observeProfile(), jobs.observeMyJobs()) { profile, mine ->
                val me = (profile as? Outcome.Success)?.value?.userId.orEmpty()
                me to (mine as? Outcome.Success)?.value.orEmpty().filter { it.keepsBusy(me) }
            }.distinctUntilChanged { a, b -> a.second.map { it.id to it.status } == b.second.map { it.id to it.status } }
                .collectLatest { (me, inHand) ->
                    var from: LatLng? = null
                    while (inHand.size > 1) {
                        // Without the location, say if not allowed yet, the order starts from a pick-up instead.
                        val at = (location.current() as? Outcome.Success)?.value
                        // A reading wanders by a few metres, which is no reason to draw it all again.
                        if (at != null && (from == null || at.distanceKmTo(from) >= MOVED_KM)) {
                            from = at
                            mutate(JobsMutation.TruckMoved(at))
                        }
                        if (at != null) mutate(JobsMutation.Planned(planner.plan(me, inHand, at)))
                        delay(LOCATE_EVERY)
                    }
                }
        }
        launch {
            jobs.observeNearbyJobs().collect { outcome ->
                // A failed list is shown as empty, with the error, rather than loading for ever.
                if (outcome is Outcome.Failure) mutate(JobsMutation.NearbyLoaded(emptyList()))
                mutate(outcome.fold(JobsMutation::NearbyLoaded, JobsMutation::Failed))
            }
        }
        launch {
            // Where the company is and what it is doing decide what, if anything, it is offered.
            combine(profiles.observeProfile(), jobs.observeMyJobs()) { profile, mine ->
                if (profile !is Outcome.Success) return@combine null
                val provider = profile.value.provider
                val found = (mine as? Outcome.Success)?.value.orEmpty()
                JobsMutation.Located(
                    provider?.availableAt,
                    approved = provider?.status == ProviderStatus.APPROVED,
                    availability = provider?.availability(profile.value.userId, found) ?: Availability.AVAILABLE,
                    me = profile.value.userId,
                    carrying = found.any { it.keepsBusy(profile.value.userId) },
                )
            }.filterNotNull().collect { mutate(it) }
        }
    }

    // Nothing is asked of this screen but to open a job, which navigation does.
    override fun handle(intent: Nothing) = Unit

    override fun reduce(state: JobsState, mutation: JobsMutation): JobsState = when (mutation) {
        is JobsMutation.Shown -> state.copy(onMap = mutation.onMap)

        is JobsMutation.Loaded -> state.copy(jobs = mutation.jobs, error = null)

        is JobsMutation.TruckMoved -> state.copy(truckAt = mutation.at)

        is JobsMutation.Planned -> state.copy(planned = mutation.order)

        is JobsMutation.StopsShown -> state.copy(stopsOnMap = mutation.onMap)

        is JobsMutation.NearbyLoaded -> state.copy(nearby = mutation.jobs)

        is JobsMutation.Located -> state.copy(
            at = mutation.at,
            approved = mutation.approved,
            availability = mutation.availability,
            me = mutation.me,
            carrying = mutation.carrying,
        )

        // Keep showing the last good list.
        is JobsMutation.Failed -> state.copy(error = mutation.error)
    }
}

private val LOCATE_EVERY = 10.seconds
private const val MOVED_KM = 0.1

/** As many as the highest price has. */
private const val PRICE_DIGITS = 6

class JobDetailViewModel(private val jobId: String, auth: AuthRepository, private val jobs: JobRepository, profiles: ProfileRepository) :
    MviViewModel<JobDetailIntent, JobDetailMutation, JobDetailState, Nothing>(JobDetailState()) {

    init {
        // A company that has switched itself off, perhaps with this job open, or has no room for it, takes nothing.
        launch {
            combine(profiles.observeProfile(), jobs.observeMyJobs(), jobs.observeJob(jobId)) { profile, mine, looked ->
                val found = (profile as? Outcome.Success)?.value ?: return@combine null
                val provider = found.provider ?: return@combine null
                val current = (mine as? Outcome.Success)?.value.orEmpty()
                val job = (looked as? Outcome.Success)?.value
                val availability = provider.availability(found.userId, current)
                val full = availability == Availability.AVAILABLE && job != null && !provider.canTake(job, found.userId, current)
                JobDetailMutation.Availability(if (full) Availability.ON_JOB else availability)
            }.filterNotNull().collect { mutate(it) }
        }
        launch {
            // A job is either one of mine, over or not, or an open one nearby that I might take.
            combine(
                auth.session.filterIsInstance<Session.SignedIn>(),
                jobs.observeJob(jobId),
                jobs.observeNearbyJobs(),
                jobs.observeRepeatOf(jobId),
            ) { session, mine, nearby, repeat ->
                val job = (mine as? Outcome.Success)?.value
                    ?: (nearby as? Outcome.Success)?.value?.firstOrNull { it.id == jobId }
                // Not being allowed to see it any more is how a job another truck has taken looks.
                if (job == null && mine is Outcome.Failure && mine.error != AppError.NotAllowed) {
                    JobDetailMutation.Failed(mine.error)
                } else {
                    // Whatever became of it: a request is asked again only once.
                    JobDetailMutation.Loaded(session.userId, job, (repeat as? Outcome.Success)?.value)
                }
            }.collect { mutation ->
                mutate(mutation)
                loadPictures()
                followTruck()
                followRating()
                followQuotes()
            }
        }
    }

    private fun followTruck() {
        if (state.value.job?.status?.isTracked != true) return
        launchOnce("truck") { jobs.observeTruck(jobId).collect { mutate(JobDetailMutation.TruckMoved(it)) } }
    }

    private fun followRating() {
        val provider = state.value.job?.providerId?.takeIf { state.value.isCustomer } ?: return
        launchOnce("rating") { jobs.observeRating(provider).collect { mutate(JobDetailMutation.Rated(it)) } }
    }

    /** A customer choosing sees every quote; a company sees its own. */
    private fun followQuotes() {
        if (state.value.job?.status != JobStatus.OPEN) return
        if (!state.value.isCustomer) {
            launchOnce("myQuote") {
                jobs.observeMyQuote(jobId).collect { if (it is Outcome.Success) mutate(JobDetailMutation.MyQuote(it.value)) }
            }
            return
        }
        launchOnce("quotes") {
            jobs.observeQuotes(jobId).collect { outcome ->
                if (outcome !is Outcome.Success) return@collect
                mutate(JobDetailMutation.Quotes(outcome.value))
                outcome.value.forEach { quote ->
                    launchOnce("rating-${quote.providerId}") {
                        jobs.observeRating(quote.providerId).collect { mutate(JobDetailMutation.QuoteRated(quote.providerId, it)) }
                    }
                }
            }
        }
    }

    private fun loadPictures() {
        val job = state.value.job ?: return
        (job.photos.flatten() + listOfNotNull(job.deliveryPhoto)).filterNot { it in state.value.pictures }.forEach { path ->
            launchOnce(path) {
                // One that can't be had stays as a placeholder, and is asked for again when the job changes.
                mutate(
                    jobs.photo(path).fold(
                        { JobDetailMutation.Picture(path, it) },
                        { JobDetailMutation.PictureMissing(path) },
                    ),
                )
            }
        }
    }

    override fun handle(intent: JobDetailIntent) {
        if (intent == JobDetailIntent.DismissError) return mutate(JobDetailMutation.ErrorSeen)
        if (intent is JobDetailIntent.TakeProof) {
            val problem = intent.photo.photoProblem
            mutate(
                if (problem == null) {
                    JobDetailMutation.Proof(intent.photo)
                } else {
                    JobDetailMutation.Failed(AppError.Invalid(problem))
                },
            )
            return
        }
        if (intent is JobDetailIntent.PriceChanged) return mutate(JobDetailMutation.Price(intent.value))
        if (intent is JobDetailIntent.NoteChanged) return mutate(JobDetailMutation.Note(intent.value))
        launchOnce("action") {
            mutate(JobDetailMutation.Working)
            val outcome = when (intent) {
                JobDetailIntent.SendQuote -> state.value.price.toIntOrNull()?.let { jobs.quote(jobId, it, state.value.note) }

                JobDetailIntent.WithdrawQuote -> jobs.withdrawQuote(jobId)

                is JobDetailIntent.AcceptQuote -> jobs.acceptQuote(jobId, intent.quote)

                JobDetailIntent.Decline -> jobs.decline(jobId)

                JobDetailIntent.SendToAnyTruck -> jobs.sendToAnyTruck(jobId)

                // Delivery is its own step, with a picture.
                JobDetailIntent.Advance ->
                    state.value.job?.status?.next
                        ?.takeIf { it != JobStatus.DELIVERED }?.let { jobs.advance(jobId, it) }

                JobDetailIntent.Deliver -> state.value.proof?.let { jobs.deliver(jobId, it) }

                JobDetailIntent.Cancel -> jobs.cancel(jobId)

                is JobDetailIntent.Rate -> jobs.rate(jobId, intent.stars)

                is JobDetailIntent.TakeProof, is JobDetailIntent.PriceChanged, is JobDetailIntent.NoteChanged,
                JobDetailIntent.DismissError,
                -> null
            }
            val done = if (intent == JobDetailIntent.Decline) JobDetailMutation.Declined else JobDetailMutation.Done
            mutate(outcome?.fold({ done }, JobDetailMutation::Failed) ?: done)
        }
    }

    override fun reduce(state: JobDetailState, mutation: JobDetailMutation): JobDetailState = when (mutation) {
        is JobDetailMutation.Availability -> state.copy(availability = mutation.value)

        // A reload must not wipe the error from the action that just failed.
        is JobDetailMutation.Loaded -> state.copy(
            userId = mutation.userId,
            job = mutation.job,
            replacement = mutation.replacement,
            loading = false,
        )

        is JobDetailMutation.TruckMoved -> state.copy(truck = mutation.at)

        is JobDetailMutation.Rated -> state.copy(companyRating = mutation.rating)

        // The form starts from what was sent. It is never emptied: a quote the server refuses is gone again a moment
        // after showing, and what was typed must still be there to send.
        is JobDetailMutation.MyQuote -> state.copy(
            myQuote = mutation.quote,
            price = mutation.quote?.priceCad?.toString() ?: state.price,
            note = mutation.quote?.note ?: state.note,
        )

        is JobDetailMutation.Price -> state.copy(price = mutation.value.take(PRICE_DIGITS), error = null)

        is JobDetailMutation.Note -> state.copy(note = mutation.value.take(Quote.MAX_NOTE), error = null)

        is JobDetailMutation.Quotes -> state.copy(quotes = mutation.quotes)

        is JobDetailMutation.QuoteRated -> state.copy(quoteRatings = state.quoteRatings + (mutation.providerId to mutation.rating))

        is JobDetailMutation.Picture ->
            state.copy(pictures = state.pictures + (mutation.path to mutation.bytes), missing = state.missing - mutation.path)

        is JobDetailMutation.PictureMissing -> state.copy(missing = state.missing + mutation.path)

        is JobDetailMutation.Proof -> state.copy(proof = mutation.photo, error = null)

        JobDetailMutation.Working -> state.copy(busy = true, error = null)

        JobDetailMutation.ErrorSeen -> state.copy(error = null)

        JobDetailMutation.Done -> state.copy(busy = false)

        JobDetailMutation.Declined -> state.copy(busy = false, declined = true)

        is JobDetailMutation.Failed -> state.copy(busy = false, loading = false, error = mutation.error)
    }
}
