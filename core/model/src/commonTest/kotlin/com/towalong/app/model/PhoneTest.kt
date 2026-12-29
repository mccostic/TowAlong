package com.towalong.app.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PhoneTest {
    @Test
    fun localNumbersGetTheNorthAmericanCode() {
        assertEquals("+15065550123", toE164("(506) 555-0123"))
        assertEquals("+15065550123", toE164("1 506 555 0123"))
    }

    @Test
    fun numbersWithAPlusKeepTheirCountry() = assertEquals("+233201234567", toE164("+233 20 123 4567"))

    @Test
    fun whatCannotBeANumberIsRefused() {
        assertNull(toE164("555 0123"))
        assertNull(toE164("cara@example.com"))
        assertNull(toE164(""))
    }
}
