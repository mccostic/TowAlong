@file:OptIn(ExperimentalCoroutinesApi::class)

package com.towalong.app.maps

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.towalong.app.data.AuthRepository
import com.towalong.app.data.JobRepository
import com.towalong.app.data.Session
import com.towalong.app.model.Job as Tow
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private const val EVERY_MS = 3000L
private const val TRIES = 3

/** What the phone says while the app follows it, where it has to say something. */
internal data class TrackingNotice(val channel: String, val title: String, val text: String)

/** The jobs whose customers are following the truck: more than one when it carries vehicles for several. */
internal fun JobRepository.trackedJobs(): Flow<List<String>> = observeMyJobs()
    .map { outcome ->
        (outcome as? Outcome.Success)?.value.orEmpty().filter { it.status.isTracked && it.providerId != null }.map { it.id }.sorted()
    }
    .distinctUntilChanged()

/**
 * Tells each customer where the truck is while it is out on their job. It belongs to the app rather than to a
 * screen, so it carries on while the driver is in another app. [follow] is only collected while there is a job:
 * that is what turns the phone's location, and the sign that it is on, off again.
 */
internal class TruckSharer(
    private val auth: AuthRepository,
    private val jobs: JobRepository,
    private val planner: RoutePlanner,
    private val follow: (TrackingNotice) -> Flow<LatLng>,
    private val scope: CoroutineScope,
) {
    private var running: Job? = null

    fun start(notice: TrackingNotice) {
        running?.cancel()
        running = scope.launch {
            auth.session
                .flatMapLatest { if (it is Session.SignedIn) jobs.trackedJobs() else flowOf(emptyList()) }
                .distinctUntilChanged()
                .collectLatest { tracked -> if (tracked.isNotEmpty()) share(tracked, notice) }
        }
    }

    private suspend fun share(tracked: List<String>, notice: TrackingNotice) = coroutineScope {
        val me = auth.session.filterIsInstance<Session.SignedIn>().first().userId
        var mine = emptyList<Tow>()
        val watching = launch {
            jobs.observeMyJobs().collect { mine = (it as? Outcome.Success)?.value ?: mine }
        }
        follow(notice)
            // Without the phone's location there is nothing to share; the job itself goes on.
            .catch { }
            // Only the newest place is worth sending after a slow one.
            .conflate()
            .collect { at ->
                tracked.forEach { job ->
                    // Refused for a moment just after the job's status changes, so it is tried again.
                    var tries = 0
                    while (jobs.shareTruck(job, at) !is Outcome.Success && ++tries < TRIES) delay(EVERY_MS)
                }
                // With several to get to, their order is kept up as the truck moves, screen open or not.
                if (mine.count { it.keepsBusy(me) } > 1) planner.plan(me, mine, at)
                delay(EVERY_MS)
            }
        watching.cancel()
    }
}

/**
 * For a towing company's screens: once it is out on a job, asks to use the location and starts sharing it. The
 * sharing then carries on by itself, also in the background, until the job is done or the driver signs out.
 */
@Composable
fun ShareTruckLocation() {
    val jobs: JobRepository = koinInject()
    val sharer: TruckSharer = koinInject()
    val tracked by produceState(emptyList<String>(), jobs) { jobs.trackedJobs().collect { value = it } }
    if (tracked.isEmpty()) return
    val notice = TrackingNotice(
        stringResource(Res.string.tracking_channel),
        stringResource(Res.string.tracking_title),
        stringResource(Res.string.tracking_text),
    )
    var allowed by remember { mutableStateOf(false) }
    val ask = rememberWithLocation { allowed = true }
    LaunchedEffect(Unit) { ask() }
    LaunchedEffect(allowed, tracked, notice) {
        if (allowed) sharer.start(notice)
    }
}
