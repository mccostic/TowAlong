package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.styles.FieldErrorStyle
import com.towalong.app.designsystem.styles.FieldStyle
import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

/**
 * A labelled text input. [error] replaces [helper] and turns the border red. Set [singleLine] to false
 * for a text area.
 */
@Composable
fun TowAlongTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    helper: String? = null,
    error: String? = null,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) { it.isEnabled = enabled }
    val text = TowAlong.typography.body.copy(color = TowAlong.colors.content)

    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { if (error != null) error(error) },
        enabled = enabled,
        textStyle = text,
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        interactionSource = interactions,
        cursorBrush = SolidColor(TowAlong.colors.primary),
        // Label and helper sit inside the decoration so screen readers announce them with the field.
        decorationBox = { input ->
            Column(verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
                TowAlongText(label, role = TextRole.Label)
                Row(
                    Modifier.fillMaxWidth().styleable(state, FieldStyle, if (error != null) FieldErrorStyle else Style),
                    horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (leadingIcon != null) TowAlongIcon(leadingIcon, null, tint = TowAlong.colors.contentMuted)
                    Box(Modifier.weight(1f)) {
                        if (value.isEmpty() && placeholder != null) TowAlongText(placeholder, muted = true)
                        input()
                    }
                    trailing?.invoke()
                }
                val message = error ?: helper
                if (message != null) {
                    TowAlongText(
                        message,
                        role = TextRole.BodySmall,
                        color = if (error != null) TowAlong.colors.danger else TowAlong.colors.contentMuted,
                    )
                }
            }
        },
    )
}

/** A [TowAlongTextField] that hides what is typed, with a show/hide button. */
@Composable
fun TowAlongPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    TowAlongTextField(
        value, onValueChange, label, modifier,
        error = error,
        keyboardType = KeyboardType.Password,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailing = {
            TowAlongText(
                if (visible) "Hide" else "Show",
                Modifier.textAction { visible = !visible },
                role = TextRole.Label,
                color = TowAlong.colors.primary,
            )
        },
    )
}
