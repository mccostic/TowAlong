package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.monthCells
import com.towalong.app.designsystem.timeSlots
import com.towalong.app.designsystem.toMinute
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

class DateTimeTest {
    @Test
    fun aMonthStartsUnderItsWeekday() {
        // February 2027 starts on a Monday and has 28 days.
        val cells = monthCells(LocalDate(2027, 2, 14))
        assertEquals(listOf(null, LocalDate(2027, 2, 1)), cells.take(2))
        assertEquals(29, cells.size)
    }

    @Test
    fun aDayIsOfferedInHalfHours() {
        val slots = timeSlots(LocalDate(2027, 1, 10), TimeZone.UTC)
        assertEquals(48, slots.size)
        assertEquals(Instant.parse("2027-01-10T23:30:00Z"), slots.last().second)
    }

    @Test
    fun secondsDoNotCount() {
        assertEquals(Instant.parse("2027-01-10T12:00:00Z"), Instant.parse("2027-01-10T12:00:59.999Z").toMinute())
    }
}
