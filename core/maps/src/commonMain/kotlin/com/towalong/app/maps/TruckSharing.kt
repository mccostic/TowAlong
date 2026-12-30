@file:OptIn(ExperimentalCoroutinesApi::class)

package com.towalong.app.maps

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.JobRepository
import com.towalong.app.model.LatLng
import com.towalong.app.model.Outcome
import com.towalong.app.model.distanceKmTo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.compose.koinInject

private const val EVERY_MS = 3000L
private const val FIX_WAIT_MS = 15_000L

/** Less than this is the fix wandering, not the truck moving. */
private const val MOVED_KM = 0.008

/** The job whose customer is following the truck, if there is one. */
internal fun JobRepository.trackedJob(): Flow<String?> = observeMyJobs()
    .map { outcome -> (outcome as? Outcome.Success)?.value?.firstOrNull { it.status.isTracked && it.providerId != null }?.id }
    .distinctUntilChanged()

/** Reports where the phone is to each job in turn that [tracked] names, for as long as it names it. */
internal suspend fun shareWhileTracked(tracked: Flow<String?>, location: DeviceLocation, jobs: JobRepository) {
    tracked.collectLatest { job ->
        if (job == null) return@collectLatest
        var sent: LatLng? = null
        while (true) {
            // A fix that never comes must not stop the reports for good.
            val fix = withTimeoutOrNull(FIX_WAIT_MS) { location.current() }
            if (fix is Outcome.Success && sent.let { it == null || it.distanceKmTo(fix.value) >= MOVED_KM }) {
                if (jobs.shareTruck(job, fix.value) is Outcome.Success) sent = fix.value
            }
            delay(EVERY_MS)
        }
    }
}

/**
 * For a towing company's screens: while it is out on a job, tells the customer where the truck is. Only while the
 * app is open, so the screen is kept on for as long.
 */
@Composable
fun ShareTruckLocation() {
    val jobs: JobRepository = koinInject()
    val location: DeviceLocation = koinInject()
    val tracked = remember(jobs) { jobs.trackedJob() }
    val job by produceState<String?>(null, tracked) { tracked.collect { value = it } }
    if (job == null) return
    KeepScreenOn()
    var allowed by remember { mutableStateOf(false) }
    val ask = rememberWithLocation { allowed = true }
    LaunchedEffect(Unit) { ask() }
    LaunchedEffect(allowed, job) {
        if (allowed) shareWhileTracked(tracked, location, jobs)
    }
}
