package com.towalong.app.feature.jobs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

class PeriodTest {
    private val month = Period.lastMonth(LocalDate(2027, 6, 30))

    @Test
    fun startsAsTheLastThirtyDays() = assertEquals(30, month.days)

    @Test
    fun neverCoversMoreThanThreeMonths() {
        val back = month.startingOn(LocalDate(2027, 1, 1))
        assertEquals(LocalDate(2027, 1, 1) to Period.MAX_DAYS, back.from to back.days)
        val later = back.endingOn(LocalDate(2027, 6, 30))
        assertEquals(LocalDate(2027, 6, 30) to Period.MAX_DAYS, later.to to later.days)
    }

    @Test
    fun neverEndsBeforeItStarts() {
        val after = month.endingOn(LocalDate(2027, 2, 1)).startingOn(LocalDate(2027, 3, 1))
        assertEquals(after.from, after.to)
    }
}
