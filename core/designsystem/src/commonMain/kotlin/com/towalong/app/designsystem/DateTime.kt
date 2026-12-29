package com.towalong.app.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TransitionHandler
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant

/**
 * The current time, to the minute, for screens that must notice it passing. It looks often rather than
 * sleeping until the next minute, so that it is right again soon after the phone wakes.
 */
@Composable
fun rememberNow(clock: Clock = Clock.System): State<Instant> = produceState(clock.now().toMinute(), clock) {
    while (true) {
        value = clock.now().toMinute()
        delay(5.seconds)
    }
}

internal fun Instant.toMinute(): Instant = Instant.fromEpochSeconds(epochSeconds - epochSeconds.mod(60L))

/** The days of [month]'s page: blanks up to the weekday it starts on, weeks beginning on Sunday. */
internal fun monthCells(month: LocalDate): List<LocalDate?> {
    val first = LocalDate(month.year, month.month, 1)
    val days = first.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1)).day
    return List<LocalDate?>(first.dayOfWeek.isoDayNumber % 7) { null } +
        List(days) { first.plus(DatePeriod(days = it)) }
}

/** Every half hour of [date] on the phone's clock. */
internal fun timeSlots(date: LocalDate, zone: TimeZone): List<Pair<LocalTime, Instant>> =
    (0 until 48).map { LocalTime(it / 2, it % 2 * 30) }
        // A time skipped or repeated by a clock change is read with the offset from before it.
        .map { it to LocalDateTime(date, it).toInstant(zone, TransitionHandler.USE_OFFSET_BEFORE) }
