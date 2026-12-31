package com.towalong.app.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * A screen for a task done in steps: the progress stays at the top, [actions] stay at the bottom, and only
 * the step between them moves. Going on is a full slide; going back is a short, quiet one.
 */
@Composable
fun TowAlongSteps(
    current: Int,
    titles: List<String>,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(step: Int) -> Unit,
) {
    val spacing = TowAlong.spacing
    val motion = TowAlong.motion
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        TowAlongStepper(
            current,
            titles.size,
            titles[current],
            Modifier.padding(start = spacing.lg, top = spacing.lg, end = spacing.lg),
        )
        AnimatedContent(
            current,
            Modifier.weight(1f).fillMaxWidth().clipToBounds(),
            transitionSpec = {
                val forward = targetState > initialState
                val time = if (forward) motion.step else motion.medium

                // How far the step travels, as a part of the width.
                fun travel(width: Int) = if (forward) width else -width / 8
                slideInHorizontally(tween(time, easing = FastOutSlowInEasing)) { travel(it) } + fadeIn(tween(time)) togetherWith
                    slideOutHorizontally(tween(time, easing = FastOutSlowInEasing)) { -travel(it) / 4 } +
                    fadeOut(tween(time / 2))
            },
        ) { step ->
            // Each step scrolls for itself, so it starts at its top.
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                ScreenColumn { content(step) }
            }
        }
        ScreenColumn(Arrangement.spacedBy(spacing.sm), actions)
    }
}

/**
 * Where someone is in a task of [count] steps: a dot for each, with the line between them filling like a
 * progress bar as they are reached. [title] names the step for a screen reader; the screen shows it in its top bar,
 * so that it takes no room here.
 */
@Composable
fun TowAlongStepper(current: Int, count: Int, title: String, modifier: Modifier = Modifier) {
    val spoken = stringResource(Res.string.step_of_titled, current + 1, count, title)
    val motion = TowAlong.motion
    val progress = remember { Animatable(current.toFloat()) }
    LaunchedEffect(current) {
        val time = if (current > progress.value) motion.step else motion.fast
        progress.animateTo(current.toFloat(), tween(time, easing = FastOutSlowInEasing))
    }
    val filled = TowAlong.colors.primary
    val empty = TowAlong.colors.border
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth().height(16.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { step ->
                if (step > 0) {
                    Box(Modifier.weight(1f).height(2.dp).background(empty)) {
                        val part = (progress.value - (step - 1)).coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(filled))
                    }
                }
                // A dot fills and grows as the line arrives at it.
                val reached = (progress.value - (step - 1)).coerceIn(0f, 1f)
                val here = (1f - kotlin.math.abs(progress.value - step)).coerceIn(0f, 1f)
                Box(Modifier.size((12 + 4 * here).dp).background(lerp(empty, filled, reached), CircleShape))
            }
        }
        TowAlongText(stringResource(Res.string.step_of, current + 1, count), role = TextRole.Caption, muted = true)
    }
}
