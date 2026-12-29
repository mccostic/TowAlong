package com.towalong.app.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.theme.TowAlong

/**
 * An icon button for the end of a text field. It takes no more room than the icon needs, so the field
 * stays the height of its neighbours; Compose still gives it a full-size touch area.
 */
@Composable
fun TowAlongFieldAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    loading: Boolean = false,
) {
    Box(
        modifier.size(TowAlong.sizes.icon).clickable(enabled = !loading, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            TowAlongSpinner(color = TowAlong.colors.primary)
        } else {
            TowAlongIcon(icon, contentDescription, tint = TowAlong.colors.primary)
        }
    }
}
