package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.styles.ChipStyle
import com.towalong.app.designsystem.theme.TowAlong
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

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
fun <T> TowAlongChoiceGroup(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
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
 * that has more; pressing it brings them into view. The selected one is scrolled to when it would be hidden.
 */
@Composable
fun <T> TowAlongScrollingChoices(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    // Where the selected chip lies along the row.
    var chosen by remember { mutableStateOf<IntRange?>(null) }
    LaunchedEffect(selected, chosen) {
        val at = chosen ?: return@LaunchedEffect
        val view = scroll.viewportSize
        if (at.first < scroll.value || at.last > scroll.value + view) {
            scroll.animateScrollTo(at.first - (view - (at.last - at.first)) / 2)
        }
    }
    fun move(direction: Int) {
        scope.launch { scroll.animateScrollBy(direction * scroll.viewportSize * 0.7f) }
    }
    Box(modifier.fillMaxWidth()) {
        Row(
            Modifier.horizontalScroll(scroll).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                TowAlongChip(
                    label(option),
                    isSelected,
                    { onSelect(option) },
                    if (isSelected) {
                        Modifier.onGloballyPositioned {
                            val start = it.positionInParent().x.roundToInt()
                            chosen = start..start + it.size.width
                        }
                    } else {
                        Modifier
                    },
                )
            }
        }
        if (scroll.canScrollBackward) {
            MoreThisWay(
                TowAlongIcons.ChevronLeft,
                stringResource(Res.string.earlier_options),
                start = true,
                Modifier.align(Alignment.CenterStart),
            ) {
                move(-1)
            }
        }
        if (scroll.canScrollForward) {
            MoreThisWay(
                TowAlongIcons.ChevronRight,
                stringResource(Res.string.more_options),
                start = false,
                Modifier.align(Alignment.CenterEnd),
            ) {
                move(1)
            }
        }
    }
}

@Composable
private fun MoreThisWay(icon: ImageVector, description: String, start: Boolean, modifier: Modifier, onClick: () -> Unit) {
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
