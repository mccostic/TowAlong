package com.towalong.app.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.Tone
import com.towalong.app.designsystem.components.TowAlongAvatar
import com.towalong.app.designsystem.components.TowAlongBadge
import com.towalong.app.designsystem.components.TowAlongDivider
import com.towalong.app.designsystem.components.TowAlongIcon
import com.towalong.app.designsystem.components.TowAlongIcons
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.theme.TowAlongTheme

internal enum class Scene { Accepted, Heading, Nearby, Company }

internal object MapColors {
    val land = Color(0xFF0E1116)
    val block = Color(0xFF141921)
    val street = Color(0xFF222A35)
    val road = Color(0xFF2E3846)
    val water = Color(0xFF0F2233)
    val route = Color(0xFFFF8A3D)
}

/** A night-time street map, drawn rather than photographed, fading out behind the text and buttons. */
@Composable
internal fun MapBackdrop(scene: Scene, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val unit = size.width / 360f
        drawRect(MapColors.land)
        // Each slide looks at a different corner of town.
        val turn = -24f + scene.ordinal * 13f
        rotate(turn) {
            val step = 58 * unit
            for (column in -8..14) {
                for (row in -8..22) {
                    if ((column * 7 + row * 3 + scene.ordinal).mod(4) == 0) {
                        drawRect(
                            MapColors.block, Offset(column * step + 6 * unit, row * step + 6 * unit),
                            Size(step - 12 * unit, step - 12 * unit),
                        )
                    }
                }
            }
            for (line in -8..22) {
                val at = line * step
                val main = line.mod(5) == 2
                val color = if (main) MapColors.road else MapColors.street
                val width = (if (main) 7f else 2f) * unit
                drawLine(color, Offset(-size.width, at), Offset(size.width * 2, at), width)
                drawLine(color, Offset(at, -size.height), Offset(at, size.height * 2), width)
            }
        }
        val river = Path().apply {
            moveTo(-20 * unit, size.height * 0.36f)
            cubicTo(
                size.width * 0.35f, size.height * 0.30f, size.width * 0.55f, size.height * 0.62f,
                size.width + 20 * unit, size.height * 0.55f,
            )
        }
        drawPath(river, MapColors.water, style = Stroke(26 * unit, cap = StrokeCap.Round))
        drawRect(
            Brush.verticalGradient(
                0f to MapColors.land, 0.24f to MapColors.land.copy(alpha = 0.85f), 0.40f to Color.Transparent,
                0.66f to Color.Transparent, 0.86f to MapColors.land.copy(alpha = 0.92f), 1f to MapColors.land,
            ),
        )
    }
}

/**
 * What happens on the map for this slide, with one of the app's own cards under it. The map takes the space
 * the card leaves, so on a small phone it shrinks rather than hides.
 */
@Composable
internal fun SlideHero(scene: Scene, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth().padding(vertical = TowAlong.spacing.sm)) {
            val truck = rememberVectorPainter(TowAlongIcons.Truck)
            Canvas(Modifier.fillMaxSize()) {
                when (scene) {
                    Scene.Accepted -> journey(truck, Offset(0.10f, 0.72f), Offset(0.90f, 0.18f), 0.45f)
                    Scene.Heading -> journey(truck, Offset(0.08f, 0.68f), Offset(0.92f, 0.26f), 0.30f)
                    Scene.Nearby -> around(truck)
                    Scene.Company -> journey(truck, Offset(0.90f, 0.72f), Offset(0.10f, 0.26f), 0.20f)
                }
            }
            when (scene) {
                Scene.Accepted -> {
                    Place("Pick-up", -0.95f, 1f)
                    Place("Drop-off", 0.95f, -1f)
                }
                Scene.Heading -> {
                    Place("Moncton", -0.95f, 1f)
                    Place("Fredericton", 0.95f, -0.8f)
                }
                Scene.Nearby -> Unit
                Scene.Company -> Place("Home", -0.95f, -0.8f)
            }
        }
        Floating {
            when (scene) {
                Scene.Accepted -> AcceptedCard()
                Scene.Heading -> HeadingCard()
                Scene.Nearby -> NearbyCard()
                Scene.Company -> CompanyCard()
            }
        }
    }
}

/** A route with its two ends and a truck part of the way along. Points are fractions of the area. */
private fun DrawScope.journey(truck: VectorPainter, from: Offset, to: Offset, progress: Float) {
    val start = Offset(from.x * size.width, from.y * size.height)
    val end = Offset(to.x * size.width, to.y * size.height)
    val first = Offset(start.x + (end.x - start.x) * 0.45f, start.y)
    val second = Offset(start.x + (end.x - start.x) * 0.55f, end.y)
    val path = Path().apply {
        moveTo(start.x, start.y)
        cubicTo(first.x, first.y, second.x, second.y, end.x, end.y)
    }
    listOf(18.dp to 0.12f, 10.dp to 0.25f, 4.dp to 1f).forEach { (width, alpha) ->
        drawPath(
            path, MapColors.route.copy(alpha = alpha),
            style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
    dot(start, Color.White)
    dot(end, MapColors.route)
    val rest = 1 - progress
    marker(truck, start * (rest * rest * rest) + first * (3 * rest * rest * progress) +
        second * (3 * rest * progress * progress) + end * (progress * progress * progress))
}

/** You in the middle, trucks around. */
private fun DrawScope.around(truck: VectorPainter) {
    val you = center
    val scale = (size.height / 220.dp.toPx()).coerceIn(0.45f, 1f)
    listOf(48.dp, 84.dp, 120.dp).forEachIndexed { index, radius ->
        val reach = radius.toPx() * scale
        drawCircle(MapColors.route.copy(alpha = 0.10f - index * 0.025f), reach, you)
        drawCircle(MapColors.route.copy(alpha = 0.45f - index * 0.12f), reach, you, style = Stroke(1.dp.toPx()))
    }
    dot(you, Color.White)
    marker(truck, you + Offset(-112.dp.toPx(), -44.dp.toPx() * scale))
    marker(truck, you + Offset(96.dp.toPx(), -60.dp.toPx() * scale))
    marker(truck, you + Offset(68.dp.toPx(), 56.dp.toPx() * scale))
}

private fun DrawScope.dot(at: Offset, color: Color) {
    drawCircle(color.copy(alpha = 0.25f), 14.dp.toPx(), at)
    drawCircle(color, 7.dp.toPx(), at)
    drawCircle(MapColors.land, 3.dp.toPx(), at)
}

private fun DrawScope.marker(truck: VectorPainter, at: Offset) {
    drawCircle(Color.Black.copy(alpha = 0.35f), 21.dp.toPx(), at + Offset(0f, 3.dp.toPx()))
    drawCircle(Color.White, 20.dp.toPx(), at)
    val icon = 24.dp.toPx()
    translate(at.x - icon / 2, at.y - icon / 2) {
        with(truck) {
            draw(Size(icon, icon), colorFilter = ColorFilter.tint(Color(0xFF9A4600)))
        }
    }
}

/** A name on the map. The biases run from -1 (left, top) to 1. */
@Composable
private fun BoxScope.Place(name: String, x: Float, y: Float) {
    TowAlongText(
        name,
        Modifier.align(BiasAlignment(x, y)).clip(CircleShape).background(MapColors.road)
            .padding(horizontal = TowAlong.spacing.md, vertical = TowAlong.spacing.xs),
        role = TextRole.Label,
    )
}

/** A light card that rises into place. */
@Composable
private fun Floating(content: @Composable ColumnScope.() -> Unit) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(600, delayMillis = 100, easing = FastOutSlowInEasing)) }
    TowAlongTheme(darkTheme = false) {
        val shape = RoundedCornerShape(TowAlong.shapes.lg)
        Column(
            Modifier.padding(bottom = TowAlong.spacing.sm).widthIn(max = 420.dp).fillMaxWidth()
                .graphicsLayer {
                    alpha = entrance.value
                    translationY = (1 - entrance.value) * 48.dp.toPx()
                }
                .shadow(24.dp, shape).clip(shape).background(TowAlong.colors.surface).padding(TowAlong.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
            content = content,
        )
    }
}

@Composable
private fun Line(
    title: String,
    detail: String,
    /** Companies get their initials; a vehicle gets a pin for where it is. */
    leading: @Composable () -> Unit = { TowAlongAvatar(title) },
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            TowAlongText(title, role = TextRole.Label, maxLines = 1)
            TowAlongText(detail, role = TextRole.BodySmall, muted = true, maxLines = 1)
        }
        trailing()
    }
}

@Composable
private fun Circle(icon: ImageVector) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(TowAlong.colors.primaryMuted), Alignment.Center) {
        TowAlongIcon(icon, null, size = 20.dp, tint = TowAlong.colors.onPrimaryMuted)
    }
}

@Composable
private fun AcceptedCard() {
    TowAlongBadge("Accepted", tone = Tone.Success)
    Line("Hub City Towing", "Flatbed · up to 3500 kg") { Circle(TowAlongIcons.Phone) }
}

@Composable
private fun HeadingCard() {
    TowAlongText("Heading to Fredericton", role = TextRole.Subtitle)
    Line("Hub City Towing", "Today, 2:00 PM") { TowAlongBadge("Flatbed", tone = Tone.Info) }
    TowAlongDivider()
    Line("Fundy Recovery", "Tomorrow, 9:30 AM") { TowAlongBadge("Wheel lift", tone = Tone.Info) }
}

@Composable
private fun NearbyCard() {
    TowAlongBadge("Looking for a truck", tone = Tone.Warning)
    Line("Honda Civic", "Dead battery · Main St, Moncton", leading = { Circle(TowAlongIcons.Pin) })
}

@Composable
private fun CompanyCard() {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        TowAlongText("On your way home", role = TextRole.Subtitle)
        TowAlongBadge("New request", tone = Tone.Success)
    }
    Line("Toyota RAV4", "Fredericton → Moncton", leading = { Circle(TowAlongIcons.Pin) })
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(TowAlong.shapes.md)).background(TowAlong.colors.primary)
            .padding(TowAlong.spacing.md),
        Alignment.Center,
    ) {
        // A picture of the button, not a button.
        TowAlongText("Accept job", role = TextRole.Label, color = TowAlong.colors.onPrimary)
    }
}
