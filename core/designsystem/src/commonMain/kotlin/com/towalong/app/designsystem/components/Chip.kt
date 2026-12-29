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
