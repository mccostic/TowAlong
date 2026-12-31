package com.towalong.app.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.TowAlong

/** A button that is only an icon, so [contentDescription] is required. */
@Composable
fun TowAlongIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Ghost,
    enabled: Boolean = true,
) {
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) { it.isEnabled = enabled }
    Box(
        modifier
            .size(TowAlong.sizes.touchTarget)
            .clickable(interactions, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .styleable(state, variant.style),
        contentAlignment = Alignment.Center,
    ) {
        TowAlongIcon(icon, contentDescription, tint = variant.content(TowAlong.colors))
    }
}
