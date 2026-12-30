package com.towalong.app.feature.request

import com.towalong.app.data.JobRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.designsystem.typicalWeightKg
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.Outcome
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock

class RequestViewModel(
    private val trips: TripRepository,
    private val jobs: JobRepository,
    private val clock: Clock,
    private val catalog: VehicleCatalog,
) : MviViewModel<RequestIntent, RequestMutation, RequestState, RequestEffect>(RequestState()) {

    init {
        launch {
            trips.observeHeadingOut().collect {
                // A failed list is shown as empty, with the error, rather than loading for ever.
                if (it is Outcome.Failure) mutate(RequestMutation.HeadingOutLoaded(emptyList()))
                mutate(it.fold(RequestMutation::HeadingOutLoaded, RequestMutation::Failed))
            }
        }
    }

    override fun handle(intent: RequestIntent) {
        when (intent) {
            is RequestIntent.Edit -> edit(intent.form)
            RequestIntent.Next -> next()
            RequestIntent.Back -> RequestStep.entries.getOrNull(state.value.step.ordinal - 1)?.let(::show)
            is RequestIntent.GoTo -> if (intent.step < state.value.step) show(intent.step)
            is RequestIntent.AddPhotos -> addPhotos(intent.photos)
            is RequestIntent.RemovePhoto ->
                edit(state.value.form.let { form -> form.copy(photos = form.photos.filterIndexed { i, _ -> i != intent.index }) })
            RequestIntent.LoadMakes -> loadMakes()
            RequestIntent.LoadModels -> loadModels()
            RequestIntent.Search -> search()
            is RequestIntent.Book -> send(intent.match)
            RequestIntent.SendToNearby -> send(match = null)
        }
    }

    private fun show(step: RequestStep) = mutate(RequestMutation.Stepped(step))

    private fun next() {
        val form = state.value.form
        when (state.value.step) {
            RequestStep.ROUTE -> if (form.hasRoute) show(RequestStep.VEHICLE)
            RequestStep.VEHICLE -> if (form.hasVehicle) show(RequestStep.CONDITION)
            RequestStep.CONDITION -> if (form.hasCondition && !hasPassed(form)) show(RequestStep.EXTRAS)
            RequestStep.EXTRAS -> show(RequestStep.SUMMARY)
            RequestStep.SUMMARY -> Unit
        }
    }

    private fun edit(changed: RequestForm) {
        val before = state.value.form
        mutate(RequestMutation.Edited(changed))
        val form = state.value.form
        fun RequestForm.lookedUp() = listOf(vehicleClass, make, model, year)
        if (form.lookedUp() == before.lookedUp()) return
        val year = form.year
        // Replaces any lookup still under way for the vehicle chosen before.
        launchLatest("specs") {
            if (form.make.isBlank() || form.model.isBlank() || year == null) return@launchLatest
            mutate(RequestMutation.SpecsLoading)
            // Without them the typical weight for the kind of vehicle is used, so a failure isn't worth an error.
            mutate(RequestMutation.Specs(catalog.specs(form.make, form.model, year).fold({ it }, { null })))
        }
    }

    private fun addPhotos(photos: List<DocumentFile>) {
        val problem = photos.firstNotNullOfOrNull { it.photoProblem }
        val form = state.value.form
        edit(form.copy(photos = (form.photos + photos.filter { it.photoProblem == null }).take(TowRequest.MAX_PHOTOS)))
        if (problem != null) mutate(RequestMutation.Failed(AppError.Invalid(problem)))
    }

    private fun hasPassed(form: RequestForm): Boolean {
        val passed = form.scheduledFor?.let { it <= clock.now() } == true
        if (passed) mutate(RequestMutation.Failed(AppError.Invalid("That time has passed. Pick a later one.")))
        return passed
    }

    private fun loadMakes() {
        if (state.value.makes.items.isNotEmpty() || state.value.makes.loading) return
        val vehicleClass = state.value.form.vehicleClass
        launchLatest("makes") {
            mutate(RequestMutation.Makes(Choices(loading = true)))
            val choices = catalog.makes(vehicleClass).toChoices()
            if (vehicleClass == state.value.form.vehicleClass) mutate(RequestMutation.Makes(choices))
        }
    }

    private fun loadModels() {
        if (state.value.models.items.isNotEmpty() || state.value.models.loading) return
        val (vehicleClass, make) = state.value.form.let { it.vehicleClass to it.make }
        if (make.isBlank()) return
        launchLatest("models") {
            mutate(RequestMutation.Models(Choices(loading = true)))
            val choices = catalog.models(make, vehicleClass).toChoices()
            val form = state.value.form
            if (vehicleClass == form.vehicleClass && make == form.make) mutate(RequestMutation.Models(choices))
        }
    }

    private fun Outcome<List<String>>.toChoices() = fold({ Choices(items = it) }, { Choices(failed = true) })

    private fun search() {
        val request = validRequest() ?: return
        launchLatest("search") {
            mutate(RequestMutation.Searching)
            val form = state.value.form
            val outcome = trips.findMatches(request)
            // The form may have been edited while we waited; stale results would be booked against it.
            if (form == state.value.form) {
                mutate(outcome.fold(RequestMutation::Found, RequestMutation::Failed))
            }
        }
    }

    private fun send(match: TripMatch?) {
        val request = validRequest() ?: return
        launchOnce("send") {
            mutate(RequestMutation.Working)
            when (val outcome = jobs.request(request, match, state.value.form.photos)) {
                is Outcome.Success -> {
                    mutate(RequestMutation.Sent)
                    emit(RequestEffect.OpenJob(outcome.value.id))
                }
                is Outcome.Failure -> mutate(RequestMutation.Failed(outcome.error))
            }
        }
    }

    private fun validRequest(): TowRequest? {
        val form = state.value.form
        val request = form.toRequest() ?: return null
        return if (hasPassed(form)) null else request
    }

    private fun RequestForm.toRequest(): TowRequest? {
        if (!isComplete) return null
        val specs = state.value.specs
        return TowRequest(
            pickup = pickup!!,
            dropoff = dropoff!!,
            vehicle = Vehicle(
                make.trim(), model.trim(), problem.trim(), vehicleClass,
                weightKg = specs?.weightKg ?: vehicleClass.typicalWeightKg,
                status = status!!, year = year, size = specs?.size,
            ),
            note = note.trim(),
            scheduledFor = scheduledFor,
        )
    }

    override fun reduce(state: RequestState, mutation: RequestMutation): RequestState = when (mutation) {
        is RequestMutation.Edited -> edited(state, mutation.form)
        is RequestMutation.HeadingOutLoaded -> state.copy(headingOut = mutation.trips)
        is RequestMutation.Stepped -> state.copy(step = mutation.step, error = null)
        RequestMutation.SpecsLoading -> state.copy(specsLoading = true)
        is RequestMutation.Specs -> state.copy(specs = mutation.specs, specsLoading = false)
        is RequestMutation.Makes -> state.copy(makes = mutation.choices)
        is RequestMutation.Models -> state.copy(models = mutation.choices)
        RequestMutation.Working -> state.copy(busy = true, error = null)
        RequestMutation.Searching -> state.copy(busy = true, searching = true, error = null)
        is RequestMutation.Found -> state.copy(busy = false, searching = false, matches = mutation.matches)
        RequestMutation.Sent -> RequestState(headingOut = state.headingOut)
        is RequestMutation.Failed -> state.copy(busy = false, searching = false, error = mutation.error)
    }

    /** A make belongs to a kind of vehicle and a model to a make, so changing one clears what hangs off it. */
    private fun edited(state: RequestState, changed: RequestForm): RequestState {
        val newClass = changed.vehicleClass != state.form.vehicleClass
        val newMake = newClass || changed.make != state.form.make
        val sameVehicle = !newMake && changed.model == state.form.model && changed.year == state.form.year
        // Only what was left over is cleared, not a value that arrived with this same change.
        val form = changed.copy(
            make = if (newClass && changed.make == state.form.make) "" else changed.make,
            model = if (newMake && changed.model == state.form.model) "" else changed.model,
        )
        return RequestState(
            form = form,
            step = state.step,
            specs = state.specs.takeIf { sameVehicle },
            specsLoading = state.specsLoading && sameVehicle,
            headingOut = state.headingOut,
            makes = if (newClass) Choices() else state.makes,
            models = if (newMake) Choices() else state.models,
        )
    }
}
