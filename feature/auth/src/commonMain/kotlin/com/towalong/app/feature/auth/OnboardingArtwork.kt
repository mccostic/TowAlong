package com.towalong.app.feature.auth

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

internal enum class Scene(val sky: Color, val glow: Color) {
    Loaded(Color(0xFF3B2416), Color(0xFFFFB067)),
    Route(Color(0xFF13283F), Color(0xFF7FB6E8)),
    Nearby(Color(0xFF2E1C33), Color(0xFFE59AB5)),
    Empty(Color(0xFF12302A), Color(0xFF8FD6B4)),
}

private val Ink = Color(0xFF0B0B0D)
private val Body = Color(0xFFE8741C)
private val Glass = Color(0xFFBFE0F5)
private val Steel = Color(0xFF8B8B95)

/** Drawn rather than photographed, so there is nothing to license. Laid out on a 360-wide page. */
@Composable
internal fun SlideArtwork(scene: Scene, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.width / 360f
        val road = size.height * 0.68f
        drawRect(Brush.verticalGradient(listOf(Ink, scene.sky, scene.sky, Ink)))
        val sun = Offset(size.width * 0.72f, road - 170 * unit)
        drawCircle(Brush.radialGradient(listOf(scene.glow.copy(alpha = 0.75f), Color.Transparent), sun, 150 * unit), 150 * unit, sun)
        drawCircle(scene.glow, 30 * unit, sun)
        hill(road, unit, 90f, Color.Black.copy(alpha = 0.25f), 0.3f)
        hill(road, unit, 55f, Color.Black.copy(alpha = 0.35f), 0.75f)

        drawRect(Color(0xFF1D1D21), Offset(0f, road), Size(size.width, 34 * unit))
        drawLine(
            Color.White.copy(alpha = 0.6f), Offset(0f, road + 24 * unit), Offset(size.width, road + 24 * unit),
            3 * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18 * unit, 14 * unit)),
        )
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Ink), road, size.height), Offset(0f, road + 34 * unit))

        when (scene) {
            Scene.Loaded -> {
                truck(Offset(70 * unit, road), unit)
                car(Offset(88 * unit, road - 36 * unit), unit)
            }
            Scene.Route -> {
                route(road, unit, scene.glow)
                truck(Offset(40 * unit, road), unit)
            }
            Scene.Nearby -> {
                val stranded = Offset(size.width * 0.72f, road - 14 * unit)
                listOf(48f, 78f, 108f).forEach {
                    drawCircle(scene.glow.copy(alpha = 0.45f), it * unit, stranded, style = Stroke(2 * unit))
                }
                car(Offset(stranded.x - 44 * unit, road), unit)
                pin(Offset(stranded.x, road - 52 * unit), unit, scene.glow)
                truck(Offset(14 * unit, road), unit * 0.8f)
            }
            Scene.Empty -> truck(Offset(100 * unit, road), unit)
        }
    }
}

private fun DrawScope.hill(road: Float, unit: Float, height: Float, color: Color, peak: Float) {
    val path = Path().apply {
        moveTo(0f, road)
        quadraticTo(size.width * peak, road - height * 2 * unit, size.width, road)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.box(at: Offset, unit: Float, x: Float, y: Float, width: Float, height: Float, color: Color, corner: Float = 4f) {
    drawRoundRect(
        color, Offset(at.x + x * unit, at.y + y * unit), Size(width * unit, height * unit), CornerRadius(corner * unit),
    )
}

private fun DrawScope.wheel(at: Offset, unit: Float, x: Float, radius: Float) {
    val centre = Offset(at.x + x * unit, at.y - radius * unit)
    drawCircle(Ink, radius * unit, centre)
    drawCircle(Steel, radius * 0.45f * unit, centre)
}

/** A flatbed, facing right, standing on [at] (its rear, at road level). */
private fun DrawScope.truck(at: Offset, unit: Float) {
    box(at, unit, 0f, -36f, 160f, 10f, Steel)
    box(at, unit, 6f, -27f, 205f, 12f, Ink)
    box(at, unit, 164f, -80f, 56f, 65f, Body, 10f)
    box(at, unit, 186f, -72f, 28f, 24f, Glass, 6f)
    box(at, unit, 182f, -88f, 18f, 8f, Color(0xFFFFD34D))
    box(at, unit, 214f, -34f, 8f, 10f, Color(0xFFFFF3B0), 2f)
    wheel(at, unit, 34f, 17f)
    wheel(at, unit, 72f, 17f)
    wheel(at, unit, 188f, 17f)
}

private fun DrawScope.car(at: Offset, unit: Float) {
    box(at, unit, 22f, -46f, 52f, 26f, Color(0xFFD9D9E0), 12f)
    box(at, unit, 30f, -41f, 17f, 13f, Glass)
    box(at, unit, 50f, -41f, 17f, 13f, Glass)
    box(at, unit, 0f, -30f, 100f, 22f, Color(0xFFD9D9E0), 10f)
    wheel(at, unit, 22f, 11f)
    wheel(at, unit, 78f, 11f)
}

private fun DrawScope.pin(tip: Offset, unit: Float, color: Color) {
    val head = Offset(tip.x, tip.y - 22 * unit)
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        lineTo(head.x - 11 * unit, head.y + 7 * unit)
        lineTo(head.x + 11 * unit, head.y + 7 * unit)
        close()
    }
    drawPath(path, color)
    drawCircle(color, 13 * unit, head)
    drawCircle(Ink, 5 * unit, head)
}

/** From here to there, over the top of the truck. */
private fun DrawScope.route(road: Float, unit: Float, color: Color) {
    val from = Offset(60 * unit, road - 110 * unit)
    val to = Offset(310 * unit, road - 60 * unit)
    val path = Path().apply {
        moveTo(from.x, from.y)
        cubicTo(130 * unit, road - 220 * unit, 230 * unit, road - 20 * unit, to.x, to.y)
    }
    drawPath(
        path, Color.White,
        style = Stroke(3 * unit, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9 * unit, 9 * unit))),
    )
    pin(from, unit, color)
    pin(to, unit, Body)
}
