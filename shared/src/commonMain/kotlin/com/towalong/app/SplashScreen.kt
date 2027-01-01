package com.towalong.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.components.TextRole
import com.towalong.app.designsystem.components.TowAlongText
import com.towalong.app.designsystem.theme.TowAlong
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

private const val SHOWN_MS = 2_000L

// The logo's own colours, which don't change with the theme.
private val TOP = Color(0xFFFF6A14)
private val BOTTOM = Color(0xFFD14A00)

/** The logo springing in over its colour, then the name and what the app is for. [onDone] a moment later. */
@Composable
internal fun SplashScreen(onDone: () -> Unit) {
    val done = rememberUpdatedState(onDone)
    val logo = remember { Animatable(0.6f) }
    val name = remember { Animatable(0f) }
    val tagline = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { logo.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow)) }
        launch { name.animateTo(1f, tween(400, delayMillis = 300)) }
        launch { tagline.animateTo(1f, tween(400, delayMillis = 550)) }
        delay(SHOWN_MS)
        done.value()
    }
    Column(
        Modifier.fillMaxSize()
            .background(Brush.linearGradient(listOf(TOP, BOTTOM)))
            // Nothing under it can be pressed through it.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }
            .padding(TowAlong.spacing.xl),
        Arrangement.spacedBy(TowAlong.spacing.md, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(Res.drawable.logo_mark),
            null,
            Modifier.size(width = 108.dp, height = 132.dp).graphicsLayer {
                scaleX = logo.value
                scaleY = logo.value
            },
        )
        TowAlongText(
            // The name is the same in every language.
            "TowAlong",
            Modifier.graphicsLayer {
                alpha = name.value
                translationY = (1f - name.value) * 20.dp.toPx()
            },
            role = TextRole.Display,
            color = Color.White,
        )
        TowAlongText(
            stringResource(Res.string.app_tagline),
            Modifier.graphicsLayer { alpha = tagline.value },
            color = Color.White,
            align = TextAlign.Center,
        )
    }
}
