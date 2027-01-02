package com.towalong.app.feature.jobs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongDateField
import com.towalong.app.designsystem.components.TowAlongEmptyState
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongLoading
import com.towalong.app.designsystem.components.TowAlongScaffold
import com.towalong.app.designsystem.components.TowAlongScreen
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.components.TowAlongTopBar
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.patterns.JobCard
import com.towalong.app.designsystem.patterns.JobCardSkeleton
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.model.JobStatus
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** There were no tows before this. */
private val EARLIEST = LocalDate(2025, 1, 1)

/** Finished jobs, between two dates. */
@Composable
fun HistoryScreen(isCompany: Boolean, onBack: () -> Unit, onOpenJob: (String) -> Unit, viewModel: HistoryViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TowAlongScaffold(topBar = { TowAlongTopBar(stringResource(Res.string.job_history), onBack = onBack) }) {
        TowAlongScreen {
            val allowed = EARLIEST..state.today
            Row(horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md)) {
                TowAlongDateField(
                    stringResource(Res.string.history_from),
                    state.period.from,
                    allowed,
                    { viewModel.onIntent(HistoryIntent.From(it)) },
                    Modifier.weight(1f),
                )
                TowAlongDateField(
                    stringResource(Res.string.history_to),
                    state.period.to,
                    allowed,
                    { viewModel.onIntent(HistoryIntent.To(it)) },
                    Modifier.weight(1f),
                )
            }
            TowAlongText(stringResource(Res.string.history_limit), role = TextRole.BodySmall, muted = true)
            AppErrorBanner(state.error)
            val jobs = state.jobs
            when {
                jobs == null -> TowAlongLoading { repeat(3) { JobCardSkeleton() } }

                jobs.isEmpty() && state.error == null -> TowAlongEmptyState(
                    TowAlongIcons.List,
                    stringResource(Res.string.history_empty),
                    stringResource(Res.string.history_empty_help),
                )

                else -> jobs.forEach { job ->
                    // Only the customer rates, and only once the vehicle is there.
                    val unrated = !isCompany && job.status == JobStatus.DELIVERED && job.rating == null
                    JobCard(job, hint = if (unrated) stringResource(Res.string.rate_hint) else null) { onOpenJob(job.id) }
                }
            }
        }
    }
}
