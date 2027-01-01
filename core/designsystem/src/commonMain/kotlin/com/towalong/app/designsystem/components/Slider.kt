package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.math.roundToInt

/** The handle: a solid capsule, wider than it is tall, on a thin track. */
private val THUMB_WIDTH = 34.dp
private val THUMB_HEIGHT = 22.dp
private val TRACK = 5.dp

/**
 * A whole number picked by sliding along [range], or by pressing anywhere on the track. The ends are named under
 * it; [label] is what screen readers call it. Sliding lands on multiples of [step] from the start of the range. A [value]
 * outside the range rests at the nearer end. [format] words a number for the ends and for screen readers.
 */
@Composable
fun TowAlongSlider(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    label: String,
    modifier: Modifier = Modifier,
    step: Int = 1,
    format: (Int) -> String = { it.toString() },
    enabled: Boolean = true,
) {
    val change by rememberUpdatedState(onValueChange)
    val steps = range.last - range.first
    fun snapped(along: Float) = (range.first + (along / step).roundToInt() * step).coerceIn(range)
    val fraction = ((value - range.first).toFloat() / steps).coerceIn(0f, 1f)
    val rightToLeft = LocalLayoutDirection.current == LayoutDirection.Rtl

    Column(modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                .height(TowAlong.sizes.touchTarget)
                .semantics {
                    contentDescription = label
                    stateDescription = format(value)
                    progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat())
                    if (enabled) {
                        setProgress {
                            change(snapped(it - range.first))
                            true
                        }
                    } else {
                        disabled()
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            // The handle's middle travels between half a handle in from either edge.
            val width = maxWidth
            val travel = width - THUMB_WIDTH
            val start = with(LocalDensity.current) { (THUMB_WIDTH / 2).toPx() }
            val length = with(LocalDensity.current) { travel.toPx() }
            fun choose(x: Float) {
                val along = ((x - start) / length).coerceIn(0f, 1f)
                change(snapped((if (rightToLeft) 1f - along else along) * steps))
            }
            if (enabled) {
                Box(
                    Modifier.matchParentSize()
                        .pointerInput(range, length, rightToLeft) { detectTapGestures { choose(it.x) } }
                        .pointerInput(range, length, rightToLeft) {
                            detectHorizontalDragGestures(onDragStart = { choose(it.x) }) { pointer, _ -> choose(pointer.position.x) }
                        },
                )
            }
            Box(Modifier.fillMaxWidth().height(TRACK).background(TowAlong.colors.surfaceMuted, CircleShape)) {
                Box(
                    Modifier.fillMaxWidth((THUMB_WIDTH / 2 + travel * fraction) / width).fillMaxHeight()
                        .background(TowAlong.colors.primary, CircleShape),
                )
            }
            Box(
                Modifier.offset(x = travel * fraction).size(THUMB_WIDTH, THUMB_HEIGHT)
                    .background(TowAlong.colors.primary, CircleShape),
            )
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            TowAlongText(format(range.first), role = TextRole.BodySmall, muted = true)
            TowAlongText(format(range.last), role = TextRole.BodySmall, muted = true)
        }
    }
}
