package com.towalong.app.designsystem.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TextSyncTest {
    private val sync = TextSync("")

    @Test
    fun aLateEchoDoesNotUndoLaterTyping() {
        assertTrue(sync.typed("a"))
        assertTrue(sync.typed("ab"))
        assertNull(sync.received("a"))
        assertNull(sync.received("ab"))
    }

    @Test
    fun aChangeMadeByTheScreenReachesTheField() {
        sync.typed("abc")
        sync.received("abc")
        assertEquals("", sync.received(""))
    }

    @Test
    fun skippedEchoesAreForgotten() {
        sync.typed("a")
        sync.typed("ab")
        assertNull(sync.received("ab"))
        assertEquals("a", sync.received("a"))
    }
}
