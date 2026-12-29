package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong
import com.towalong.app.designsystem.tokens.TowAlongColors
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class Tone(
    internal val foreground: TowAlongColors.() -> Color,
    internal val background: TowAlongColors.() -> Color,
    internal val icon: ImageVector,
) {
    Neutral({ content }, { surfaceMuted }, TowAlongIcons.Info),
    Info({ info }, { infoMuted }, TowAlongIcons.Info),
    Success({ success }, { successMuted }, TowAlongIcons.Check),
    Warning({ warning }, { warningMuted }, TowAlongIcons.Warning),
    Danger({ danger }, { dangerMuted }, TowAlongIcons.Warning),
}

/** A short status word. */
@Composable
fun TowAlongBadge(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral) {
    TowAlongText(
        text,
        modifier.background(tone.background(TowAlong.colors), CircleShape)
            .padding(horizontal = TowAlong.spacing.sm, vertical = TowAlong.spacing.xxs),
        role = TextRole.Caption,
        color = tone.foreground(TowAlong.colors),
    )
}

/** A message that stays on the screen next to what it is about. Announced to screen readers. */
@Composable
fun TowAlongAlert(message: String, modifier: Modifier = Modifier, tone: Tone = Tone.Info, title: String? = null) {
    Row(
        modifier.fillMaxWidth()
            .background(tone.background(TowAlong.colors), RoundedCornerShape(TowAlong.shapes.md))
            .padding(TowAlong.spacing.md)
            .semantics(mergeDescendants = true) {
                liveRegion = if (tone == Tone.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite
            },
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
    ) {
        CompositionLocalProvider(LocalContentColor provides tone.foreground(TowAlong.colors)) {
            TowAlongIcon(tone.icon, contentDescription = null)
            Column {
                if (title != null) TowAlongText(title, role = TextRole.Label)
                TowAlongText(message, role = TextRole.BodySmall)
            }
        }
    }
}

/** A grey placeholder shaped like content that is still loading. */
@Composable
fun TowAlongSkeleton(modifier: Modifier = Modifier, height: Dp = 16.dp) {
    val alpha by rememberInfiniteTransition().animateFloat(
        0.45f, 1f, infiniteRepeatable(tween(TowAlong.motion.slow), RepeatMode.Reverse),
    )
    Box(
        modifier.fillMaxWidth().height(height).alpha(alpha)
            .background(TowAlong.colors.surfaceMuted, RoundedCornerShape(TowAlong.shapes.sm))
            .progressSemantics(),
    )
}

/** [progress] from 0 to 1. */
@Composable
fun TowAlongProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val fraction = progress.coerceIn(0f, 1f)
    Box(modifier.fillMaxWidth().height(TowAlong.spacing.sm).background(TowAlong.colors.surfaceMuted, CircleShape).progressSemantics(fraction)) {
        Box(Modifier.fillMaxWidth(fraction).height(TowAlong.spacing.sm).background(TowAlong.colors.primary, CircleShape))
    }
}

/** What a list shows when it has nothing, with the way forward. */
@Composable
fun TowAlongEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(TowAlong.spacing.xl),
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TowAlongIcon(icon, null, size = TowAlong.sizes.iconLg, tint = TowAlong.colors.contentMuted)
        TowAlongText(title, role = TextRole.Subtitle)
        TowAlongText(message, muted = true, align = androidx.compose.ui.text.style.TextAlign.Center)
        action?.invoke()
    }
}
