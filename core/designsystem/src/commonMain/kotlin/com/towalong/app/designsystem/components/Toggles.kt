package com.towalong.app.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong

/** The whole row is the control: bigger target, and the label is read with the state. */
@Composable
private fun ControlRow(label: String, enabled: Boolean, modifier: Modifier, control: @Composable () -> Unit) {
    Row(
        modifier.fillMaxWidth().defaultMinSize(minHeight = TowAlong.sizes.touchTarget).alpha(if (enabled) 1f else 0.4f),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        control()
        TowAlongText(label, Modifier.weight(1f))
    }
}

@Composable
fun TowAlongCheckbox(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(TowAlong.shapes.sm)
    ControlRow(label, enabled, modifier.toggleable(checked, enabled, Role.Checkbox, onValueChange = onCheckedChange)) {
        Box(
            Modifier.size(TowAlong.sizes.icon)
                .background(if (checked) TowAlong.colors.primary else Color.Transparent, shape)
                .border(2.dp, if (checked) TowAlong.colors.primary else TowAlong.colors.borderStrong, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) TowAlongIcon(TowAlongIcons.Check, null, size = TowAlong.sizes.iconSm, tint = TowAlong.colors.onPrimary)
        }
    }
}

@Composable
fun <T> TowAlongRadioGroup(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.selectableGroup()) {
        options.forEach { option ->
            val on = option == selected
            ControlRow(label(option), true, Modifier.selectable(on, role = Role.RadioButton) { onSelect(option) }) {
                Box(
                    Modifier.size(TowAlong.sizes.icon)
                        .border(2.dp, if (on) TowAlong.colors.primary else TowAlong.colors.borderStrong, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Box(Modifier.size(TowAlong.spacing.md).background(TowAlong.colors.primary, CircleShape))
                }
            }
        }
    }
}

@Composable
fun TowAlongSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val duration = tween<Color>(TowAlong.motion.fast)
    val track by animateColorAsState(if (checked) TowAlong.colors.primary else TowAlong.colors.borderStrong, duration)
    val thumbOffset by animateDpAsState(if (checked) 20.dp else 0.dp, tween(TowAlong.motion.fast))

    Row(
        modifier.fillMaxWidth()
            .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
            .alpha(if (enabled) 1f else 0.4f)
            .toggleable(checked, enabled, Role.Switch, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongText(label, Modifier.weight(1f))
        Box(Modifier.size(width = 48.dp, height = 28.dp).background(track, CircleShape).padding(4.dp)) {
            Box(Modifier.offset(x = thumbOffset).size(20.dp).background(TowAlong.colors.background, CircleShape))
        }
    }
}
