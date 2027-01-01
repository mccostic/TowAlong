package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.towalong.app.designsystem.theme.TowAlong

/**
 * A small setting shown as its [value] with a pencil, to sit inside something bigger and be changed by pressing.
 * [description] says what it is to screen readers, which would otherwise hear only the value.
 */
@Composable
fun TowAlongEditPill(value: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(TowAlong.colors.primaryMuted)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .defaultMinSize(minHeight = TowAlong.sizes.controlSm)
            .padding(horizontal = TowAlong.spacing.md),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongText(value, role = TextRole.Label, color = TowAlong.colors.onPrimaryMuted, maxLines = 1)
        TowAlongIcon(TowAlongIcons.Edit, null, size = TowAlong.sizes.iconSm, tint = TowAlong.colors.onPrimaryMuted)
    }
}
