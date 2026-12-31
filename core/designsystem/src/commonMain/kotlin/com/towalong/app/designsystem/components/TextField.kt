package com.towalong.app.designsystem.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.styles.FieldErrorStyle
import com.towalong.app.designsystem.styles.FieldStyle
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * A labelled text input. [error] replaces [helper] and turns the border red. Set [singleLine] to false
 * for a text area. [digitsOnly] refuses anything else, pasted text included.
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
    digitsOnly: Boolean = false,
    /** Hidden where the surroundings already say what the field is for; screen readers still hear it. */
    showLabel: Boolean = true,
) {
    val field = rememberSyncedTextFieldState(value, onValueChange)
    val interactions = remember { MutableInteractionSource() }

    BasicTextField(
        state = field,
        modifier = modifier.fillMaxWidth().semantics {
            if (!showLabel) contentDescription = label
            if (error != null) error(error)
        },
        enabled = enabled,
        inputTransformation = if (digitsOnly) DigitsOnly() else null,
        textStyle = TowAlong.typography.body.copy(color = TowAlong.colors.content),
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minLines),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        interactionSource = interactions,
        cursorBrush = SolidColor(TowAlong.colors.primary),
        decorator = fieldDecorator(
            label.takeIf { showLabel }, field.text.isEmpty(), placeholder, helper, error, leadingIcon, trailing, enabled, interactions,
        ),
    )
}

/** Keeps digits, up to [maxLength] of them. */
internal class DigitsOnly(private val maxLength: Int = Int.MAX_VALUE) : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence().toString()
        val kept = typed.filter(Char::isDigit).take(maxLength)
        if (kept != typed) replace(0, length, kept)
    }
}

/** Label and helper sit inside the decoration so screen readers announce them with the field. */
@Composable
private fun fieldDecorator(
    label: String?,
    empty: Boolean,
    placeholder: String?,
    helper: String?,
    error: String?,
    leadingIcon: ImageVector?,
    trailing: (@Composable () -> Unit)?,
    enabled: Boolean,
    interactions: MutableInteractionSource,
): TextFieldDecorator {
    val state = rememberUpdatedStyleState(interactions) { it.isEnabled = enabled }
    return TextFieldDecorator { input ->
        Column(verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
            if (label != null) TowAlongText(label, role = TextRole.Label)
            Row(
                Modifier.fillMaxWidth().styleable(state, FieldStyle, if (error != null) FieldErrorStyle else Style),
                horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) TowAlongIcon(leadingIcon, null, tint = TowAlong.colors.contentMuted)
                Box(Modifier.weight(1f)) {
                    if (empty && placeholder != null) TowAlongText(placeholder, muted = true)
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
    }
}

/** A text field that hides what is typed, with a show/hide button. */
@Composable
fun TowAlongPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
) {
    var visible by remember { mutableStateOf(false) }
    val field = rememberSyncedTextFieldState(value, onValueChange)
    val interactions = remember { MutableInteractionSource() }

    BasicSecureTextField(
        state = field,
        modifier = modifier.fillMaxWidth().semantics { if (error != null) error(error) },
        textStyle = TowAlong.typography.body.copy(color = TowAlong.colors.content),
        interactionSource = interactions,
        cursorBrush = SolidColor(TowAlong.colors.primary),
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.Hidden,
        decorator = fieldDecorator(
            label, field.text.isEmpty(), null, null, error, null,
            {
                TowAlongFieldAction(
                    if (visible) TowAlongIcons.EyeOff else TowAlongIcons.Eye,
                    if (visible) stringResource(Res.string.hide_password) else stringResource(Res.string.show_password),
                    { visible = !visible },
                )
            },
            true, interactions,
        ),
    )
}
