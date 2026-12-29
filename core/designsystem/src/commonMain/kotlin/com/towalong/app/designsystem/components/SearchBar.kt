package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.towalong.app.designsystem.theme.TowAlong

/** The rounded bar at the top of a search screen: back, what is typed, clear. It takes the keyboard. */
@Composable
fun TowAlongSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val field = rememberSyncedTextFieldState(value, onValueChange)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Row(
        modifier.fillMaxWidth().clip(CircleShape).background(TowAlong.colors.surfaceMuted)
            .heightIn(min = TowAlong.sizes.controlLg).padding(horizontal = TowAlong.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongIconButton(TowAlongIcons.Back, "Back", onBack)
        BasicTextField(
            state = field,
            modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = placeholder },
            textStyle = TowAlong.typography.body.copy(color = TowAlong.colors.content),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(TowAlong.colors.primary),
            decorator = { input ->
                Box {
                    if (field.text.isEmpty()) TowAlongText(placeholder, muted = true, maxLines = 1)
                    input()
                }
            },
        )
        if (value.isEmpty()) {
            Spacer(Modifier.width(TowAlong.spacing.md))
        } else {
            TowAlongIconButton(TowAlongIcons.Close, "Clear", { onValueChange("") })
        }
    }
}

/** A choice with an icon in front, such as "Choose on map". */
@Composable
fun TowAlongActionRow(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TowAlong.sizes.controlLg).padding(horizontal = TowAlong.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongIcon(icon, null, tint = TowAlong.colors.primary)
        TowAlongText(text)
    }
}
