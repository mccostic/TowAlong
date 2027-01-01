package com.towalong.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private const val SHOWN_MS = 2_000L

// One unit of the logo's drawing, as large as the launch screens show it.
private val UNIT = 1.92.dp

// The logo's own colours, which don't change with the theme.
private val BACKGROUND = Color.White
private val INK = Color(0xFF1C1F27)
private val ORANGE = Color(0xFFF25C05)
private val MUTED = Color(0xFF666C78)

/**
 * Starts as the system's launch screen leaves off, with the logo in the middle, so nothing jumps. Then a dot drives
 * the road, the pin hops as it gets there, and the name comes up underneath. [onDone] a moment later.
 */
@Composable
internal fun SplashScreen(onDone: () -> Unit) {
    val done = rememberUpdatedState(onDone)
    val drive = remember { Animatable(0f) }
    val hop = remember { Animatable(0f) }
    val name = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { drive.animateTo(1f, tween(850, delayMillis = 150, easing = FastOutSlowInEasing)) }
        launch {
            delay(950)
            hop.animateTo(1f, tween(140))
            hop.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow))
        }
        launch { name.animateTo(1f, tween(400, delayMillis = 300)) }
        launch { tagline.animateTo(1f, tween(400, delayMillis = 550)) }
        delay(SHOWN_MS)
        done.value()
    }
    Box(
        Modifier.fillMaxSize()
            .background(BACKGROUND)
            // Nothing under it can be pressed through it.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        // Where the launch screens put it: the middle of the drawing, (50.5, 47.5), in the middle of the window.
        RouteMark(
            drive = { drive.value },
            hop = { hop.value },
            Modifier.align(Alignment.Center).offset(x = UNIT * -0.5f, y = UNIT * 2.5f).size(UNIT * 100),
        )
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.weight(1f))
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(start = TowAlong.spacing.xl, top = UNIT * 50, end = TowAlong.spacing.xl),
                Arrangement.spacedBy(TowAlong.spacing.md),
                Alignment.CenterHorizontally,
            ) {
                TowAlongText(
                    // The name is the same in every language.
                    "TowAlong",
                    Modifier.graphicsLayer {
                        alpha = name.value
                        translationY = (1f - name.value) * 20.dp.toPx()
                    },
                    role = TextRole.Display,
                    color = INK,
                )
                TowAlongText(
                    stringResource(Res.string.app_tagline),
                    Modifier.graphicsLayer { alpha = tagline.value },
                    color = MUTED,
                    align = TextAlign.Center,
                )
            }
        }
    }
}

/** The logo, drawn on the same 100 x 100 square as design/logo. */
@Composable
private fun RouteMark(drive: () -> Float, hop: () -> Float, modifier: Modifier) {
    val route = remember {
        Path().apply {
            moveTo(27f, 75f)
            cubicTo(27f, 59f, 70f, 66f, 66f, 49f)
            cubicTo(63f, 36f, 34f, 46f, 40f, 30f)
            cubicTo(43f, 24f, 52f, 24f, 60f, 26f)
        }
    }
    val marker = remember {
        Path().apply {
            moveTo(70f, 45f)
            cubicTo(70f, 45f, 57f, 32.5f, 57f, 24f)
            arcTo(Rect(Offset(70f, 24f), 13f), 180f, 180f, false)
            cubicTo(83f, 32.5f, 70f, 45f, 70f, 45f)
            close()
        }
    }
    val measure = remember { PathMeasure().apply { setPath(route, false) } }
    Canvas(modifier) {
        scale(size.minDimension / 100f, pivot = Offset.Zero) {
            drawPath(route, INK, style = Stroke(9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            val from = Offset(27f, 75f)
            drawCircle(INK, 9f, from)
            drawCircle(BACKGROUND, 3.5f, from)
            val driven = drive()
            if (driven > 0f && driven < 1f) {
                val at = measure.getPosition(measure.length * driven)
                drawCircle(ORANGE, 6f, at)
                drawCircle(BACKGROUND, 2.5f, at)
            }
            translate(top = hop() * -7f) {
                drawPath(marker, ORANGE)
                drawCircle(BACKGROUND, 5f, Offset(70f, 24f))
            }
        }
    }
}
