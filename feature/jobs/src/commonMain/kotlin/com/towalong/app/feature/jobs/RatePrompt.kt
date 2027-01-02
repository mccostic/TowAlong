package com.towalong.app.feature.jobs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.towalong.app.data.JobRepository
import com.towalong.app.data.ViewSettings
import com.towalong.app.designsystem.components.TowAlongBottomSheet
import com.towalong.app.designsystem.components.TowAlongButton
import com.towalong.app.designsystem.components.TowAlongRating
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.patterns.AppErrorBanner
import com.towalong.app.designsystem.routeLabel
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.model.AppError
import com.towalong.app.model.Job
import com.towalong.app.model.JobStatus
import com.towalong.app.model.Outcome
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** A delivery older than this is no longer asked about; its card in the history still says it can be rated. */
private val RECENT = 7.days

data class RateState(val job: Job? = null, val error: AppError? = null)

sealed interface RateIntent {
    data class Rate(val stars: Int) : RateIntent
    data object Later : RateIntent
}

sealed interface RateMutation {
    data class Ask(val job: Job?) : RateMutation
    data class Failed(val error: AppError) : RateMutation
}

/** Asks a customer, once, how each tow just delivered went. */
class RatePromptViewModel(private val jobs: JobRepository, private val views: ViewSettings, clock: Clock) :
    MviViewModel<RateIntent, RateMutation, RateState, Nothing>(RateState()) {

    // What would be asked about now; the newest is the one shown.
    private var waiting = emptyList<Job>()

    init {
        val now = clock.now()
        launch {
            // Far enough ahead that a tow asked for while the app stays open is still among them.
            jobs.observeHistory(now - RECENT, now + 365.days).collect { outcome ->
                // Nothing is said about a failure: there is no question to put, and the history says it.
                val found = (outcome as? Outcome.Success)?.value ?: return@collect
                waiting = found.filter { it.status == JobStatus.DELIVERED && it.rating == null && !views.askedToRate(it.id) }
                mutate(RateMutation.Ask(waiting.firstOrNull()))
            }
        }
    }

    override fun handle(intent: RateIntent) {
        val job = state.value.job ?: return
        when (intent) {
            is RateIntent.Rate -> launch {
                when (val rated = jobs.rate(job.id, intent.stars)) {
                    is Outcome.Success -> done()
                    is Outcome.Failure -> mutate(RateMutation.Failed(rated.error))
                }
            }

            RateIntent.Later -> done()
        }
    }

    // All that are waiting, so that answering one does not bring up the next.
    private fun done() {
        views.rememberAskedToRate(waiting.map { it.id })
        waiting = emptyList()
        mutate(RateMutation.Ask(null))
    }

    override fun reduce(state: RateState, mutation: RateMutation): RateState = when (mutation) {
        is RateMutation.Ask -> RateState(mutation.job, state.error.takeIf { mutation.job?.id == state.job?.id })
        is RateMutation.Failed -> state.copy(error = mutation.error)
    }
}

/** For a customer's screens: put over whichever is showing once their vehicle has been dropped off. */
@Composable
fun RatePrompt(onOpenJob: (String) -> Unit, viewModel: RatePromptViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val job = state.job ?: return
    TowAlongBottomSheet(stringResource(Res.string.rate_prompt_title), { viewModel.onIntent(RateIntent.Later) }) {
        TowAlongText(job.routeLabel)
        AppErrorBanner(state.error)
        TowAlongRating(0, onRate = { viewModel.onIntent(RateIntent.Rate(it)) })
        TowAlongButton(
            stringResource(Res.string.see_delivery),
            {
                viewModel.onIntent(RateIntent.Later)
                onOpenJob(job.id)
            },
            variant = ButtonVariant.Secondary,
        )
        TowAlongButton(stringResource(Res.string.not_now), { viewModel.onIntent(RateIntent.Later) }, variant = ButtonVariant.Ghost)
    }
}
