package com.towalong.app.designsystem.components

import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
import com.towalong.app.designsystem.styles.ButtonSize
import com.towalong.app.designsystem.styles.ButtonVariant
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

/** While [loading] the button shows a spinner and cannot be pressed again. */
@Composable
fun TowAlongButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Medium,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val active = enabled && !loading
    val busy = stringResource(Res.string.loading)
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) { it.isEnabled = enabled }
    val content = variant.content(TowAlong.colors)

    Row(
        modifier
            // Small buttons still get a full-size touch area.
            .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
            .clickable(interactions, indication = null, enabled = active, role = Role.Button, onClick = onClick)
            .semantics { if (loading) stateDescription = busy }
            .styleable(state, variant.style, size.style),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (loading) {
                TowAlongSpinner(size = TowAlong.sizes.iconSm)
            } else if (icon != null) {
                TowAlongIcon(icon, contentDescription = null, size = TowAlong.sizes.iconSm)
            }
            TowAlongText(text, role = TextRole.Label)
        }
    }
}
