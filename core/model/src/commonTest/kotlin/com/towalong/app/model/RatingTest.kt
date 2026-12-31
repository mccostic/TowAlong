package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals

class RatingTest {
    @Test
    fun theAverageIsRoundedToATenth() {
        assertEquals(47, Rating(count = 3, total = 14).tenths)
        assertEquals(50, Rating(count = 1, total = 5).tenths)
        assertEquals(0, Rating().tenths)
    }
}
