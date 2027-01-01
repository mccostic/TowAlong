package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong

/** Two to four equal options that switch what is shown. */
@Composable
fun <T> TowAlongSegmentedControl(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outer = RoundedCornerShape(TowAlong.shapes.md)
    val inner = RoundedCornerShape(TowAlong.shapes.sm)
    Row(modifier.fillMaxWidth().background(TowAlong.colors.surfaceMuted, outer).padding(TowAlong.spacing.xs).selectableGroup()) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier.weight(1f)
                    .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
                    .background(if (on) TowAlong.colors.surface else Color.Transparent, inner)
                    .border(TowAlong.sizes.hairline, if (on) TowAlong.colors.borderStrong else Color.Transparent, inner)
                    .selectable(on, role = Role.Tab) { onSelect(option) },
                contentAlignment = Alignment.Center,
            ) {
                TowAlongText(
                    label(option),
                    role = TextRole.Label,
                    color = if (on) LocalContentColor.current else TowAlong.colors.contentMuted,
                    align = TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Two to four equal options to answer a question with, as on a form: each its own box, the one picked filled and
 * outlined in the brand's colour. To switch what is shown, use [TowAlongSegmentedControl].
 */
@Composable
fun <T> TowAlongSegmentedChoice(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(TowAlong.shapes.md)
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.4f).selectableGroup(),
        Arrangement.spacedBy(TowAlong.spacing.sm),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier.weight(1f)
                    .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
                    .clip(shape)
                    .background(if (on) TowAlong.colors.primaryMuted else TowAlong.colors.surface)
                    .border(TowAlong.sizes.focusBorder, if (on) TowAlong.colors.primary else TowAlong.colors.borderStrong, shape)
                    .selectable(on, enabled = enabled, role = Role.RadioButton) { onSelect(option) }
                    .padding(horizontal = TowAlong.spacing.sm),
                contentAlignment = Alignment.Center,
            ) {
                TowAlongText(label(option), role = TextRole.Label, align = TextAlign.Center)
            }
        }
    }
}
