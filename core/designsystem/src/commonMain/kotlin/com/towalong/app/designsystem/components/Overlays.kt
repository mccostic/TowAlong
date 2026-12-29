package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/** A question that has to be answered before going on. */
@Composable
fun TowAlongDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.widthIn(max = TowAlong.sizes.contentMaxWidth)
                .background(TowAlong.colors.surface, RoundedCornerShape(TowAlong.shapes.lg))
                .padding(TowAlong.spacing.xl),
            verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        ) {
            CompositionLocalProvider(LocalContentColor provides TowAlong.colors.content) {
                TowAlongText(title, role = TextRole.Title)
                TowAlongText(message, muted = true)
                TowAlongButton(
                    confirmLabel, onConfirm, Modifier.fillMaxWidth(),
                    variant = if (destructive) ButtonVariant.Destructive else ButtonVariant.Primary,
                )
                TowAlongButton(dismissLabel, onDismiss, Modifier.fillMaxWidth(), variant = ButtonVariant.Ghost)
            }
        }
    }
}

/** A panel from the bottom edge. Tapping outside, or back, dismisses it. */
@Composable
fun TowAlongBottomSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Box(
                Modifier.fillMaxSize().clickable(
                    remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onDismiss,
                ),
            )
            val top = TowAlong.shapes.lg
            Column(
                Modifier.widthIn(max = TowAlong.sizes.contentMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .background(TowAlong.colors.surface, RoundedCornerShape(topStart = top, topEnd = top))
                    // Swallow taps so they don't reach the dismiss layer behind.
                    .clickable(remember { MutableInteractionSource() }, indication = null) {}
                    .padding(TowAlong.spacing.lg)
                    .semantics { paneTitle = title },
                verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
            ) {
                CompositionLocalProvider(LocalContentColor provides TowAlong.colors.content) {
                    TowAlongText(title, role = TextRole.Subtitle)
                    content()
                }
            }
        }
    }
}

/** A brief confirmation that goes away by itself. Show it by giving a non-null [message]. */
@Composable
fun TowAlongToast(message: String?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    if (message == null) return
    LaunchedEffect(message) {
        delay(4.seconds)
        onDismiss()
    }
    TowAlongText(
        message,
        modifier.padding(TowAlong.spacing.lg)
            .background(TowAlong.colors.content, RoundedCornerShape(TowAlong.shapes.md))
            .padding(horizontal = TowAlong.spacing.lg, vertical = TowAlong.spacing.md)
            .semantics { liveRegion = LiveRegionMode.Polite },
        role = TextRole.Label,
        color = TowAlong.colors.background,
    )
}
