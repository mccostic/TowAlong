package com.towalong.app.feature.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.Layout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.maps.AreaMap
import com.towalong.app.maps.JobRadius
import com.towalong.app.maps.MapPin
import com.towalong.app.maps.PlaceField
import com.towalong.app.maps.headingTo
import com.towalong.app.model.Job
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** The open requests around where the company is: a car at each pick-up, its details below once pressed. */
@Composable
fun RequestsMapScreen(onBack: () -> Unit, onOpenJob: (String) -> Unit) {
    TowAlongScaffold(topBar = { TowAlongTopBar(stringResource(Res.string.requests_around), onBack = onBack) }) {
        RequestsMap(onOpenJob, Modifier.fillMaxSize())
    }
}

/** The map and what goes with it, for the screen above and the Jobs tab. */
@Composable
internal fun RequestsMap(onOpenJob: (String) -> Unit, modifier: Modifier = Modifier, viewModel: RequestsMapViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val onIntent = viewModel::onIntent
    Column(modifier) {
        val at = state.at
        val requests = state.requests.orEmpty()
        val spacing = TowAlong.spacing
        Column(Modifier.padding(horizontal = spacing.lg, vertical = spacing.sm), Arrangement.spacedBy(spacing.sm)) {
            AppErrorBanner(state.error)
            if (state.located) {
                PlaceField(
                    stringResource(Res.string.take_jobs_near),
                    stringResource(Res.string.choose_where),
                    at,
                    trailing = at?.let { { JobRadius(it, state.radiusKm) { km -> onIntent(RequestsMapIntent.Look(it, km)) } } },
                ) { onIntent(RequestsMapIntent.Look(it, state.radiusKm)) }
            }
            if (at != null) {
                TowAlongText(
                    if (state.requests ==
                        null
                    ) {
                        stringResource(Res.string.looking_for_requests)
                    } else {
                        stringResource(Res.string.requests_found, requests.size, state.radiusKm)
                    },
                    muted = true,
                )
            }
        }
        if (at == null) return@Column
        val pins = requests.map { job ->
            // Each car points the way it is to be taken.
            val heading = job.request.pickup.location.headingTo(job.request.dropoff.location)
            MapPin(job.id, job.request.pickup.location, job.request.pickup.name, heading, job.id == state.selectedId)
        }
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            AreaMap(at.location, state.radiusKm, pins, { onIntent(RequestsMapIntent.Select(it)) }, Modifier.fillMaxSize()) {
                // Without a map the requests are still here to be read.
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(spacing.lg),
                    Arrangement.spacedBy(spacing.sm),
                ) {
                    requests.forEach { job -> JobCard(job, weightOf(job)) { onOpenJob(job.id) } }
                }
            }
        }
        if (requests.isNotEmpty()) {
            Box(Modifier.padding(spacing.lg)) { PickedRequest(requests, state.selectedId, onOpenJob) }
        }
    }
}

/**
 * The card of the request picked, in a space as tall as the tallest of them. The map takes what is left, and one
 * that changed size with every car pressed would flash as it redrew.
 */
@Composable
private fun PickedRequest(requests: List<Job>, selectedId: String?, onOpenJob: (String) -> Unit) {
    val picked = requests.indexOfFirst { it.id == selectedId }
    Layout(
        content = {
            requests.forEach { job -> JobCard(job, weightOf(job)) { onOpenJob(job.id) } }
        },
    ) { cards, constraints ->
        val measured = cards.map { it.measure(constraints.copy(minHeight = 0)) }
        // Only the one picked is placed, so the others are neither seen nor pressed.
        layout(constraints.maxWidth, measured.maxOf { it.height }) { measured.getOrNull(picked)?.place(0, 0) }
    }
}

/** What the truck would be carrying. */
@Composable
private fun weightOf(job: Job): String = stringResource(Res.string.kg, job.request.vehicles.sumOf { it.weightKg })
