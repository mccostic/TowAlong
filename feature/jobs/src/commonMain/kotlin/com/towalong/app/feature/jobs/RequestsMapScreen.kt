package com.towalong.app.feature.jobs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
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
import com.towalong.app.maps.isTrucksMapShown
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
    val at = state.at
    val requests = state.requests.orEmpty()
    val spacing = TowAlong.spacing

    // Where to look, and how many were found there.
    val search: @Composable ColumnScope.() -> Unit = {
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
            val found = state.requests?.let { stringResource(Res.string.requests_found, requests.size, state.radiusKm) }
            TowAlongText(found ?: stringResource(Res.string.looking_for_requests), muted = true)
        }
    }

    // Without a map there is nothing to float over: the requests are listed under the search.
    if (at == null || !isTrucksMapShown()) {
        Column(
            modifier.verticalScroll(rememberScrollState()).padding(spacing.lg),
            Arrangement.spacedBy(spacing.sm),
        ) {
            search()
            requests.forEach { job -> JobCard(job, weightOf(job)) { onOpenJob(job.id) } }
        }
        return
    }

    val pins = requests.map { job ->
        // Each car points the way it is to be taken.
        val heading = job.request.pickup.location.headingTo(job.request.dropoff.location)
        MapPin(job.id, job.request.pickup.location, job.request.pickup.name, heading, job.id == state.selectedId)
    }
    // The map has the whole view; everything else sits over the top of it, clear of the buttons at the bottom.
    Box(modifier.clipToBounds()) {
        AreaMap(at.location, state.radiusKm, pins, { onIntent(RequestsMapIntent.Select(it)) }, Modifier.fillMaxSize())
        Column(Modifier.padding(spacing.md), Arrangement.spacedBy(spacing.sm)) {
            val shape = RoundedCornerShape(TowAlong.shapes.lg)
            Column(
                Modifier.fillMaxWidth().background(TowAlong.colors.surface, shape).padding(spacing.md),
                Arrangement.spacedBy(spacing.sm),
                content = search,
            )
            PickedRequest(requests, state.selectedId, onOpenJob)
        }
    }
}

/** The card of the request picked; nothing until one is. */
@Composable
private fun PickedRequest(requests: List<Job>, selectedId: String?, onOpenJob: (String) -> Unit) {
    val job = requests.find { it.id == selectedId } ?: return
    JobCard(job, weightOf(job)) { onOpenJob(job.id) }
}

/** What the truck would be carrying. */
@Composable
private fun weightOf(job: Job): String = stringResource(Res.string.kg, job.request.vehicles.sumOf { it.weightKg })
