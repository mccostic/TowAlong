package com.towalong.app.designsystem.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * Compose's field owns its text, while screens here own it in their state. This keeps the two agreeing
 * without the field being overwritten by its own earlier keystrokes coming back late.
 */
internal class TextSync(initial: String) {
    private var latest = initial
    private val unanswered = ArrayDeque<String>()

    /** The field now holds [text]; true if the screen needs telling. */
    fun typed(text: String): Boolean {
        if (text == latest) return false
        latest = text
        unanswered.addLast(text)
        return true
    }

    /** The screen now holds [value]; returns what to put in the field, or null to leave it alone. */
    fun received(value: String): String? {
        val echo = unanswered.indexOf(value)
        if (echo >= 0) {
            repeat(echo + 1) { unanswered.removeFirst() }
            return null
        }
        if (value == latest) return null
        latest = value
        unanswered.clear()
        return value
    }
}

@Composable
internal fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val field = rememberTextFieldState(value)
    val sync = remember { TextSync(value) }
    val report by rememberUpdatedState(onValueChange)
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect { if (sync.typed(it)) report(it) }
    }
    LaunchedEffect(value) { sync.received(value)?.let(field::setTextAndPlaceCursorAtEnd) }
    return field
}
