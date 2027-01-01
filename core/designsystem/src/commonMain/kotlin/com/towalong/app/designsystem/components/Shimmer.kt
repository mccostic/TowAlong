package com.towalong.app.designsystem.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

// Placeholders for content that is loading. Build a screen's loading state from the same pieces, in the same
// places, as what will replace it, so nothing jumps when it arrives.

private const val SWEEP_MILLIS = 1300
private val BAND = 240.dp

/** The grey of a placeholder, with a band of light passing over it. With no connection the light stops: nothing is coming. */
@Composable
fun Modifier.shimmer(shape: Shape = RoundedCornerShape(TowAlong.shapes.sm)): Modifier {
    // Tinted from the text colour rather than the muted surface, which is too faint to see on white.
    val base = TowAlong.colors.content.copy(alpha = 0.09f).compositeOver(TowAlong.colors.surface)
    if (LocalOffline.current) return clip(shape).background(base)
    val light = Color.White.copy(alpha = if (base.luminance() > 0.5f) 0.7f else 0.08f)
    val progress by rememberInfiniteTransition().animateFloat(
        0f,
        1f,
        infiniteRepeatable(tween(SWEEP_MILLIS, easing = LinearEasing), RepeatMode.Restart),
    )
    var left by remember { mutableStateOf(0f) }
    return clip(shape)
        .onGloballyPositioned { left = it.positionInRoot().x }
        .drawBehind {
            val band = BAND.toPx()
            // Measured from the screen's edge, so every placeholder is lit by the same passing band.
            val start = -band + progress * (band * 3) - left
            drawRect(base)
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, light, Color.Transparent),
                    Offset(start, 0f),
                    Offset(
                        start + band,
                        band / 3,
                    ),
                ),
            )
        }
}

/** Wraps the placeholders of one loading area, which screen readers then announce once. */
@Composable
fun TowAlongLoading(modifier: Modifier = Modifier, spacing: Dp = TowAlong.spacing.md, content: @Composable ColumnScope.() -> Unit) {
    val loading = stringResource(Res.string.loading)
    Column(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = loading
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        },
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** A block the width of its parent. */
@Composable
fun TowAlongSkeleton(modifier: Modifier = Modifier, height: Dp = 16.dp) {
    Box(modifier.fillMaxWidth().height(height).shimmer())
}

/** A line of text of [role]'s height, [width] of the way across. */
@Composable
fun TowAlongSkeletonText(width: Float = 1f, role: TextRole = TextRole.Body, modifier: Modifier = Modifier) {
    val (line, bar) = when (role) {
        TextRole.Headline -> 34.dp to 26.dp
        TextRole.Title -> 28.dp to 22.dp
        TextRole.Subtitle -> 24.dp to 18.dp
        TextRole.BodySmall, TextRole.Label -> 18.dp to 12.dp
        else -> 22.dp to 14.dp
    }
    Box(modifier.fillMaxWidth(width).height(line), contentAlignment = Alignment.CenterStart) {
        Box(Modifier.fillMaxWidth().height(bar).shimmer(CircleShape))
    }
}

@Composable
fun TowAlongSkeletonCircle(size: Dp = 40.dp) {
    Box(Modifier.size(size).shimmer(CircleShape))
}

/** The shape of a [TowAlongListItem]. [index] varies the line lengths, so a list doesn't look ruled. */
@Composable
fun TowAlongSkeletonListItem(index: Int = 0, leading: Boolean = false, supporting: Boolean = false) {
    val width = listOf(0.55f, 0.4f, 0.65f, 0.48f, 0.35f)[index % 5]
    Row(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = TowAlong.sizes.touchTarget).padding(vertical = TowAlong.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading) TowAlongSkeletonCircle()
        Column(Modifier.weight(1f)) {
            TowAlongSkeletonText(width)
            if (supporting) TowAlongSkeletonText(width * 1.4f, TextRole.BodySmall)
        }
    }
}

/** A label and the box of a text field. */
@Composable
fun TowAlongSkeletonField() {
    Column(verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
        TowAlongSkeletonText(0.25f, TextRole.Label)
        Box(Modifier.fillMaxWidth().height(TowAlong.sizes.controlLg).shimmer(RoundedCornerShape(TowAlong.shapes.md)))
    }
}

@Composable
fun TowAlongSkeletonButton(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(TowAlong.sizes.touchTarget).shimmer(RoundedCornerShape(TowAlong.shapes.md)))
}
