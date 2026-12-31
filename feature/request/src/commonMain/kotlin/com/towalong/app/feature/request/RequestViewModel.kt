package com.towalong.app.feature.request

import com.towalong.app.data.JobRepository
import com.towalong.app.data.TripRepository
import com.towalong.app.designsystem.typicalWeightKg
import com.towalong.app.model.AppError
import com.towalong.app.model.DocumentFile
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.model.Problem
import com.towalong.app.model.TowRequest
import com.towalong.app.model.TripMatch
import com.towalong.app.model.Vehicle
import com.towalong.app.model.VehicleClass
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull

class RequestViewModel(
    private val trips: TripRepository,
    private val jobs: JobRepository,
    private val clock: Clock,
    private val catalog: VehicleCatalog,
) : MviViewModel<RequestIntent, RequestMutation, RequestState, RequestEffect>(RequestState()) {

    override fun handle(intent: RequestIntent) {
        when (intent) {
            is RequestIntent.Edit -> edit(intent.form)

            RequestIntent.Next -> next()

            RequestIntent.DismissError -> mutate(RequestMutation.ErrorSeen)

            RequestIntent.AddVehicle -> addVehicle()

            is RequestIntent.EditVehicle -> editVehicle(intent.index)

            is RequestIntent.RemoveVehicle -> removeVehicle(intent.index)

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

            is RequestIntent.Repeat -> repeat(intent.jobId)
        }
    }

    private var repeated = false

    /** Everything as it was, except the time, which is why it is being asked again. */
    private fun repeat(jobId: String) {
        // Asked each time the screen appears; what has been changed since must stay.
        if (repeated) return
        repeated = true
        launchOnce("repeat") {
            mutate(RequestMutation.Working)
            val job = jobs.observeMyJobs().mapNotNull { outcome ->
                (outcome as? Outcome.Success)?.value?.find { it.id == jobId }
            }.first()
            // Only a first request can be asked again.
            if (job.request.repeatOf != null) return@launchOnce mutate(RequestMutation.Sent)
            // Stored, so that the old request doesn't stay open. On the side: the new one needn't wait for it.
            if (job.status == JobStatus.EXPIRED) launch { jobs.expire(job.id) }
            val vehicles = job.request.vehicles.mapIndexed { index, vehicle ->
                // A picture that can't be fetched is left out, and can be added again.
                AddedVehicle(vehicle, job.photosOf(index).mapNotNull { (jobs.photo(it) as? Outcome.Success)?.value?.let(::picture) })
            }
            val form = RequestForm(
                pickup = job.request.pickup,
                dropoff = job.request.dropoff,
                note = job.request.note,
                added = vehicles.dropLast(1),
                repeatOf = job.id,
            )
            switchTo(form.holding(vehicles.last()))
            // Where the time is chosen.
            show(RequestStep.CONDITION)
        }
    }

    private fun picture(bytes: ByteArray): DocumentFile {
        val png = bytes.size > 1 && bytes[0] == 0x89.toByte() && bytes[1] == 'P'.code.toByte()
        return DocumentFile(if (png) "photo.png" else "photo.jpg", bytes)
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
        lookUp(form)
    }

    private fun lookUp(form: RequestForm) {
        val year = form.year
        // Replaces any lookup still under way for the vehicle chosen before.
        launchLatest("specs") {
            if (form.make.isBlank() || form.model.isBlank() || year == null) return@launchLatest
            mutate(RequestMutation.SpecsLoading)
            // Without them the typical weight for the kind of vehicle is used, so a failure isn't worth an error.
            mutate(RequestMutation.Specs(catalog.specs(form.make, form.model, year).fold({ it }, { null })))
        }
    }

    private fun switchTo(form: RequestForm) {
        mutate(RequestMutation.Switched(form))
        lookUp(form)
    }

    private fun addVehicle() {
        val form = state.value.form
        if (!form.hasVehicle || !form.hasCondition || state.value.specsLoading) return
        if (form.added.size >= TowRequest.MAX_VEHICLES - 1) return
        switchTo(form.holding(null).copy(added = form.added + current(form)))
        show(RequestStep.VEHICLE)
    }

    private fun editVehicle(index: Int) {
        val form = state.value.form
        val chosen = form.added.getOrNull(index)
        if (chosen != null) {
            // The two change places, so one not yet finished is dropped.
            val added = if (form.hasVehicle && form.hasCondition) {
                form.added.toMutableList().also { it[index] = current(form) }
            } else {
                form.added.filterIndexed { i, _ -> i != index }
            }
            switchTo(form.holding(chosen).copy(added = added))
        }
        show(RequestStep.VEHICLE)
    }

    private fun removeVehicle(index: Int) {
        val form = state.value.form
        if (index in form.added.indices) {
            mutate(RequestMutation.Edited(form.copy(added = form.added.filterIndexed { i, _ -> i != index })))
        } else if (form.added.isNotEmpty()) {
            // The one in the fields goes, and the one before it takes its place.
            switchTo(form.holding(form.added.last()).copy(added = form.added.dropLast(1)))
            if (state.value.step == RequestStep.VEHICLE) show(RequestStep.CONDITION)
        }
    }

    /** The form with [chosen] in its fields, or with them empty. */
    private fun RequestForm.holding(chosen: AddedVehicle?): RequestForm {
        val vehicle = chosen?.vehicle
        return copy(
            photos = chosen?.photos.orEmpty(),
            vehicleClass = vehicle?.vehicleClass ?: VehicleClass.CAR,
            make = vehicle?.make.orEmpty(),
            model = vehicle?.model.orEmpty(),
            year = vehicle?.year,
            status = vehicle?.status,
            problem = vehicle?.problem.orEmpty(),
        )
    }

    private fun current(form: RequestForm) = AddedVehicle(currentVehicle(form), form.photos)

    private fun currentVehicle(form: RequestForm): Vehicle {
        val specs = state.value.specs
        return Vehicle(
            form.make.trim(),
            form.model.trim(),
            form.problem.trim(),
            form.vehicleClass,
            weightKg = specs?.weightKg ?: form.vehicleClass.typicalWeightKg,
            status = form.status!!,
            year = form.year,
            size = specs?.size,
        )
    }

    private fun addPhotos(photos: List<DocumentFile>) {
        val problem = photos.firstNotNullOfOrNull { it.photoProblem }
        val form = state.value.form
        edit(form.copy(photos = (form.photos + photos.filter { it.photoProblem == null }).take(TowRequest.MAX_PHOTOS)))
        if (problem != null) mutate(RequestMutation.Failed(AppError.Invalid(problem)))
    }

    private fun hasPassed(form: RequestForm): Boolean {
        val passed = form.scheduledFor?.let { it <= clock.now() } == true
        if (passed) mutate(RequestMutation.Failed(AppError.Invalid(Problem.TIME_PASSED)))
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
            // Watched, not asked once: a truck that stops its listing must not stay here to be booked.
            trips.observeMatches(request).collect { outcome ->
                // The form may have been edited while we waited; stale results would be booked against it.
                if (form == state.value.form) {
                    mutate(outcome.fold(RequestMutation::Found, RequestMutation::Failed))
                }
            }
        }
    }

    private fun send(match: TripMatch?) {
        val request = validRequest() ?: return
        launchOnce("send") {
            mutate(RequestMutation.Working)
            when (
                val outcome = jobs.request(
                    request,
                    match,
                    state.value.form.let { form ->
                        form.added.map { it.photos } +
                            listOf(form.photos)
                    },
                )
            ) {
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
        val vehicles = added.map { it.vehicle } + currentVehicle(this)
        return TowRequest(
            pickup = pickup!!,
            dropoff = dropoff!!,
            vehicle = vehicles.first(),
            moreVehicles = vehicles.drop(1),
            note = note.trim(),
            scheduledFor = scheduledFor,
            repeatOf = repeatOf,
        )
    }

    override fun reduce(state: RequestState, mutation: RequestMutation): RequestState = when (mutation) {
        is RequestMutation.Edited -> edited(state, mutation.form)

        is RequestMutation.Switched -> RequestState(form = mutation.form, step = state.step)

        is RequestMutation.Stepped -> state.copy(step = mutation.step, error = null)

        RequestMutation.SpecsLoading -> state.copy(specsLoading = true)

        is RequestMutation.Specs -> state.copy(specs = mutation.specs, specsLoading = false)

        is RequestMutation.Makes -> state.copy(makes = mutation.choices)

        is RequestMutation.Models -> state.copy(models = mutation.choices)

        RequestMutation.Working -> state.copy(busy = true, error = null)

        RequestMutation.ErrorSeen -> state.copy(error = null)

        RequestMutation.Searching -> state.copy(busy = true, searching = true, error = null)

        // A later change to the list must not end the wait for a request being sent.
        is RequestMutation.Found ->
            state.copy(busy = state.busy && !state.searching, searching = false, matches = mutation.matches)

        RequestMutation.Sent -> RequestState()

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
            makes = if (newClass) Choices() else state.makes,
            models = if (newMake) Choices() else state.models,
        )
    }
}
