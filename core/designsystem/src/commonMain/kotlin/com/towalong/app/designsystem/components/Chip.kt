package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.styles.ChipStyle
import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

@Composable
fun TowAlongChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) {
        it.isEnabled = enabled
        it.isSelected = selected
    }
    Row(
        modifier
            .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
            .selectable(selected, interactions, indication = null, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .styleable(state, ChipStyle),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The tick means selection does not rest on colour alone.
        if (selected) TowAlongIcon(TowAlongIcons.Check, null, size = TowAlong.sizes.iconSm)
        TowAlongText(label, role = TextRole.Label)
    }
}

/** Pick one of a few options, wrapping onto as many lines as needed. */
@Composable
fun <T> TowAlongChoiceGroup(options: List<T>, selected: T?, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier.selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
    ) {
        options.forEach { option -> TowAlongChip(label(option), option == selected, { onSelect(option) }) }
    }
}

/**
 * Pick one of several options on a single line that scrolls sideways. An arrow over a fade marks each side
 * that has more; pressing it brings them into view.
 */
@Composable
fun <T> TowAlongScrollingChoices(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun move(direction: Int) {
        scope.launch { scroll.animateScrollBy(direction * scroll.viewportSize * 0.7f) }
    }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.horizontalScroll(scroll).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        ) {
            options.forEach { option -> TowAlongChip(label(option), option == selected, { onSelect(option) }) }
        }
        if (scroll.canScrollBackward) {
            MoreThisWay(TowAlongIcons.ChevronLeft, "Show earlier options", start = true, Modifier.align(Alignment.CenterStart)) {
                move(-1)
            }
        }
        if (scroll.canScrollForward) {
            MoreThisWay(TowAlongIcons.ChevronRight, "Show more options", start = false, Modifier.align(Alignment.CenterEnd)) {
                move(1)
            }
        }
    }
}

@Composable
private fun MoreThisWay(
    icon: ImageVector,
    description: String,
    start: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val solid = TowAlong.colors.background
    val clear = solid.copy(alpha = 0f)
    Box(
        modifier.size(TowAlong.sizes.touchTarget)
            .background(Brush.horizontalGradient(if (start) listOf(solid, solid, clear) else listOf(clear, solid, solid)))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = if (start) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        TowAlongIcon(icon, description, tint = TowAlong.colors.primary)
    }
}
