package com.towalong.app.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private const val PUSH_MILLIS = 800
private const val LEAVE_MILLIS = 200

/** Heavy to get going, and easing to a stop. */
private val Heave = CubicBezierEasing(0.45f, 0f, 0.35f, 1f)

/**
 * A switch whose ball is pushed across by a tiny person. There is no room for them until the ball has moved: they come
 * in from the end it is leaving, and are gone once it is home.
 */
@Composable
internal fun PushedToggle(checked: Boolean, track: Color, modifier: Modifier = Modifier) {
    // From off (0) to on (1).
    val position = remember { Animatable(if (checked) 1f else 0f) }
    val presence = remember { Animatable(0f) }
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (position.value == target) return@LaunchedEffect
        presence.snapTo(1f)
        position.animateTo(target, tween((PUSH_MILLIS * abs(target - position.value)).toInt(), easing = Heave))
        presence.animateTo(0f, tween(LEAVE_MILLIS))
    }
    val light = TowAlong.colors.background
    Canvas(modifier.size(width = 48.dp, height = 28.dp)) {
        val round = CornerRadius(size.height / 2)
        val shape = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, round)) }
        drawPath(shape, track)
        val ballX = (14 + 20 * position.value).dp.toPx()
        drawCircle(light, 10.dp.toPx(), Offset(ballX, size.height / 2))
        // The way they are pushing: rightwards to switch on.
        val facing = if (checked) 1f else -1f
        // The track left behind the ball, in dp.
        val room = 4 + 20 * if (checked) position.value else 1f - position.value
        val shown = ((room - 7) / 5).coerceIn(0f, 1f) * presence.value
        if (shown > 0f) {
            // Kept inside the track, so they step in from its end.
            clipPath(shape) {
                drawPusher(
                    hands = ballX - facing * 10.dp.toPx(),
                    facing = facing,
                    stride = (position.value * 4 * PI).toFloat(),
                    color = light.copy(alpha = shown),
                )
            }
        }
    }
}

/**
 * Someone bent into a heavy load: head down, back at a slant, arms against it and legs driving from well behind.
 * [hands] is where they touch it; everything else trails back from there.
 */
private fun DrawScope.drawPusher(hands: Float, facing: Float, stride: Float, color: Color) {
    fun at(back: Float, down: Float) = Offset(hands - facing * back.dp.toPx(), down.dp.toPx())
    fun line(from: Offset, to: Offset, width: Float = 2f) = drawLine(color, from, to, width.dp.toPx(), StrokeCap.Round)

    val shoulders = at(4.5f, 12f)
    val hips = at(9.5f, 17f)
    // The two legs take turns: one reaching forward under the body while the other drives off behind.
    for (phase in listOf(stride, stride + PI.toFloat())) {
        val back = 11f + 4f * sin(phase)
        val foot = at(back, 24.5f - 2f * max(0f, -cos(phase)))
        // A knee bends towards where they are going, less so the straighter the leg is behind them.
        val knee = at((9.5f + back) / 2 - 2.5f * (15f - back) / 8f - 0.5f, 20.5f)
        line(hips, knee)
        line(knee, foot)
    }
    line(shoulders, hips, width = 2.6f)
    val elbow = at(2.5f, 15.5f)
    line(shoulders, elbow, width = 1.6f)
    line(elbow, at(0.3f, 13f), width = 1.6f)
    drawCircle(color, 2.8f.dp.toPx(), at(3f, 8f))
}
