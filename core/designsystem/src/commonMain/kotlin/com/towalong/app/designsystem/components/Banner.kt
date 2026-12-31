package com.towalong.app.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * A banner that drops from the top of the screen, over whatever is there, and leaves by itself or at a tap.
 * It is seen however far the page is scrolled. For what should stay on the page and be noticed there, use
 * [TowAlongAlert]. Call it with a null [message] while there is nothing to say,
 * rather than not calling it, so that it can slide away.
 */
@Composable
fun TowAlongBanner(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral) {
    val dismissLabel = stringResource(Res.string.dismiss)
    // Saved, so that coming back to a screen does not say the same thing again.
    var dismissed by rememberSaveable(message) { mutableStateOf(false) }
    val visible = remember { MutableTransitionState(false) }
    visible.targetState = message != null && !dismissed
    // What it last said, for it to keep saying while it leaves.
    val said = remember { arrayOf("" to Tone.Neutral) }
    if (message != null) said[0] = message to tone
    val dismiss by rememberUpdatedState {
        dismissed = true
        onDismiss()
    }
    if (message != null && !dismissed) {
        LaunchedEffect(message) {
            delay(SHOWN_FOR)
            dismiss()
        }
    }
    if (!visible.currentState && !visible.targetState) return

    Popup(popupPositionProvider = TopOfWindow) {
        AnimatedVisibility(
            visible,
            enter = slideInVertically(tween(TowAlong.motion.step)) { -it } + fadeIn(tween(TowAlong.motion.medium)),
            exit = slideOutVertically(tween(TowAlong.motion.medium)) { -it } + fadeOut(tween(TowAlong.motion.medium)),
        ) {
            val (text, shown) = said[0]
            // The colours of a highlighted card. A failure is still told apart, by a red sign.
            val fill = TowAlong.colors.primaryMuted
            val ink = TowAlong.colors.onPrimaryMuted
            val sign = if (shown == Tone.Danger) TowAlong.colors.danger else ink
            Row(
                modifier.statusBarsPadding()
                    .padding(horizontal = TowAlong.spacing.lg, vertical = TowAlong.spacing.sm)
                    .widthIn(max = TowAlong.sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .background(fill, RoundedCornerShape(TowAlong.shapes.md))
                    .clickable(onClickLabel = dismissLabel) { dismiss() }
                    .padding(TowAlong.spacing.lg)
                    .semantics(mergeDescendants = true) {
                        liveRegion = if (shown == Tone.Danger) LiveRegionMode.Assertive else LiveRegionMode.Polite
                    },
                horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalContentColor provides ink) {
                    TowAlongIcon(shown.icon, contentDescription = null, tint = sign)
                    TowAlongText(text, Modifier.weight(1f), role = TextRole.BodySmall)
                }
            }
        }
    }
}

/** Long enough to read two lines without hurrying. A tap sends it away sooner. */
private val SHOWN_FOR = 10.seconds

private object TopOfWindow : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset((windowSize.width - popupContentSize.width) / 2, 0)
}
