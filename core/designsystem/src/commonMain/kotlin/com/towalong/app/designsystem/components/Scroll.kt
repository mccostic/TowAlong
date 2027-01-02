package com.towalong.app.designsystem.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity

/**
 * Whether the last finger down landed on something that is itself dragged, such as a map, so the page must stay
 * still. It is read as the drag happens, which is sooner than the page could be recomposed.
 */
internal class ScrollHold : NestedScrollConnection {
    var held = false

    // The page's own scroll asks here first; taking all of it leaves the page where it is.
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (held && source == NestedScrollSource.UserInput) available else Offset.Zero

    // Nor does it coast on once the finger is lifted.
    override suspend fun onPreFling(available: Velocity): Velocity = if (held) available else Velocity.Zero
}

private val LocalScrollHold = staticCompositionLocalOf<ScrollHold?> { null }

/** A page that scrolls, except under a finger on something in it marked [holdsScroll]. Give [content] the modifier. */
@Composable
internal fun HoldableScroll(content: @Composable (scroll: Modifier) -> Unit) {
    val hold = remember { ScrollHold() }
    val scroll = rememberScrollState()
    // Each new finger starts free; what it lands on, which hears of it after the page does, may then hold it.
    val modifier = Modifier.onDown(hold) { hold.held = false }.nestedScroll(hold).verticalScroll(scroll)
    CompositionLocalProvider(LocalScrollHold provides hold) { content(modifier) }
}

/** Dragging here moves this, not the page it is on. */
@Composable
fun Modifier.holdsScroll(): Modifier {
    val hold = LocalScrollHold.current ?: return this
    return onDown(hold) { hold.held = true }
}

/** Only watched on the way down: what is under the finger still gets all of it. */
private fun Modifier.onDown(key: Any, action: () -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        action()
    }
}
