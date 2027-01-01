package com.towalong.app.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val PUSH_MILLIS = 600
private const val HOP_MILLIS = 350

/**
 * A switch whose ball is pushed across by a tiny person. Having got it there, they hop over it, ready to push it back.
 * [position] runs from off (0) to on (1); the side is which of the ball's sides they are on, left (-1) to right (1).
 */
@Composable
internal fun PushedToggle(checked: Boolean, track: Color, modifier: Modifier = Modifier) {
    val position = remember { Animatable(if (checked) 1f else 0f) }
    val side = remember { Animatable(if (checked) 1f else -1f) }
    LaunchedEffect(checked) {
        val target = if (checked) 1f else 0f
        if (position.value != target) {
            // Behind the ball first, which matters only if switched again before they were ready.
            val behind = if (checked) -1f else 1f
            if (side.value != behind) side.animateTo(behind, tween(HOP_MILLIS))
            position.animateTo(target, tween((PUSH_MILLIS * abs(target - position.value)).toInt()))
        }
        val ahead = if (checked) 1f else -1f
        if (side.value != ahead) side.animateTo(ahead, tween(HOP_MILLIS, easing = LinearEasing))
    }
    val ball = TowAlong.colors.background
    val ink = TowAlong.colors.content
    // Taller than its track: the hop goes over the top of it.
    Canvas(modifier.size(width = 76.dp, height = 44.dp)) {
        val trackTop = 16.dp.toPx()
        val trackHeight = 28.dp.toPx()
        drawRoundRect(track, Offset(0f, trackTop), Size(size.width, trackHeight), CornerRadius(trackHeight / 2))
        // The ball stops short of each end, leaving the person somewhere to stand.
        val ballX = (26 + 24 * position.value).dp.toPx()
        drawCircle(ball, 11.dp.toPx(), Offset(ballX, trackTop + trackHeight / 2))
        val height = 1f - side.value * side.value
        drawPerson(
            feet = Offset(ballX + (16 * side.value).dp.toPx(), (41 - 23 * height).dp.toPx()),
            // Facing the ball.
            facing = if (side.value <= 0f) 1f else -1f,
            step = sin(position.value * 4 * PI).toFloat(),
            effort = sin(position.value * PI).toFloat(),
            // Light on the track, dark while above it, where light wouldn't show.
            color = lerp(ball, ink, height),
        )
    }
}

/** A stick figure about 20dp tall. [effort] leans them into the ball with their arms out. */
private fun DrawScope.drawPerson(feet: Offset, facing: Float, step: Float, effort: Float, color: Color) {
    fun at(forward: Float, up: Float) = Offset(feet.x + (forward * facing).dp.toPx(), feet.y - up.dp.toPx())
    fun limb(from: Offset, to: Offset) = drawLine(color, from, to, 2.dp.toPx(), StrokeCap.Round)

    val hips = at(0f, 7f)
    val shoulders = at(3f * effort, 13f)
    limb(hips, at(-1.5f + 3.5f * step - 2f * effort, 0f))
    limb(hips, at(1.5f - 3.5f * step, 0f))
    limb(hips, shoulders)
    // Arms hang until there is something to push.
    limb(shoulders, at(1f + 4.5f * effort, 7f + 4f * effort))
    drawCircle(color, 3.dp.toPx(), at(4f * effort, 17f))
}
