package com.towalong.app.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.theme.TowAlong

/** One way of showing a screen's content. [label] is for screen readers; [marked] puts a dot on it. */
data class ViewOption(val icon: ImageVector, val label: String, val marked: Boolean = false)

/** A small pill of icons, for a top bar, to switch how a screen is shown: the chosen one slides into place. */
@Composable
fun TowAlongViewSwitch(options: List<ViewOption>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val width = TowAlong.sizes.touchTarget
    val at by animateDpAsState(width * selected)
    Box(modifier.background(TowAlong.colors.surfaceMuted, CircleShape).padding(TowAlong.spacing.xs)) {
        Box(Modifier.offset(x = at).size(width, TowAlong.sizes.touchTarget).background(TowAlong.colors.primary, CircleShape))
        Row(Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                val on = index == selected
                Box(
                    Modifier.size(width, TowAlong.sizes.touchTarget).clip(CircleShape)
                        .selectable(on, role = Role.Tab) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    TowAlongIcon(option.icon, option.label, tint = if (on) TowAlong.colors.onPrimary else TowAlong.colors.contentMuted)
                    if (option.marked && !on) {
                        Box(
                            Modifier.align(Alignment.TopEnd).padding(TowAlong.spacing.sm).size(TowAlong.spacing.sm)
                                .background(TowAlong.colors.primary, CircleShape),
                        )
                    }
                }
            }
        }
    }
}
