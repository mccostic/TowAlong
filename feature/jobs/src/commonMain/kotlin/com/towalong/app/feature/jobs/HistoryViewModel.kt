package com.towalong.app.feature.jobs

import com.towalong.app.data.JobRepository
import com.towalong.app.model.AppError
import com.towalong.app.model.Job
import com.towalong.app.model.fold
import com.towalong.app.mvi.MviViewModel
import kotlin.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** The days history is read for, both included. Never more than [MAX_DAYS], so a look back stays a small read. */
data class Period(val from: LocalDate, val to: LocalDate) {
    /** With a new first day; the last one follows if it would be before it or too far after. */
    fun startingOn(day: LocalDate): Period = Period(day, to.coerceIn(day, day.plus(DatePeriod(days = MAX_DAYS - 1))))

    /** With a new last day; the first one follows likewise. */
    fun endingOn(day: LocalDate): Period = Period(from.coerceIn(day.minus(DatePeriod(days = MAX_DAYS - 1)), day), day)

    val days: Int get() = from.daysUntil(to) + 1

    companion object {
        /** A year, leap day and all. */
        const val MAX_DAYS = 366

        fun lastMonth(today: LocalDate) = Period(today.minus(DatePeriod(days = 29)), today)
    }
}

data class HistoryState(
    val today: LocalDate,
    val period: Period = Period.lastMonth(today),
    /** Null while they are read. */
    val jobs: List<Job>? = null,
    val error: AppError? = null,
)

sealed interface HistoryIntent {
    data class From(val day: LocalDate) : HistoryIntent
    data class To(val day: LocalDate) : HistoryIntent
}

sealed interface HistoryMutation {
    data class Chosen(val period: Period) : HistoryMutation
    data class Loaded(val jobs: List<Job>) : HistoryMutation
    data class Failed(val error: AppError) : HistoryMutation
}

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(jobs: JobRepository, clock: Clock, zone: TimeZone) :
    MviViewModel<HistoryIntent, HistoryMutation, HistoryState, Nothing>(HistoryState(clock.now().toLocalDateTime(zone).date)) {

    init {
        launch {
            state.map { it.period }.distinctUntilChanged().collectLatest { period ->
                val until = period.to.plus(DatePeriod(days = 1))
                jobs.observeHistory(period.from.atStartOfDayIn(zone), until.atStartOfDayIn(zone)).collect {
                    mutate(it.fold(HistoryMutation::Loaded, HistoryMutation::Failed))
                }
            }
        }
    }

    override fun handle(intent: HistoryIntent) {
        val period = state.value.period
        mutate(
            HistoryMutation.Chosen(
                when (intent) {
                    is HistoryIntent.From -> period.startingOn(intent.day)
                    is HistoryIntent.To -> period.endingOn(intent.day)
                },
            ),
        )
    }

    override fun reduce(state: HistoryState, mutation: HistoryMutation): HistoryState = when (mutation) {
        is HistoryMutation.Chosen ->
            if (mutation.period == state.period) state else state.copy(period = mutation.period, jobs = null, error = null)

        is HistoryMutation.Loaded -> state.copy(jobs = mutation.jobs, error = null)

        is HistoryMutation.Failed -> state.copy(jobs = state.jobs.orEmpty(), error = mutation.error)
    }
}
