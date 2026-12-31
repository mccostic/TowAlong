package com.towalong.app.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.styleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.KeyboardType
import com.towalong.app.designsystem.styles.FieldErrorStyle
import com.towalong.app.designsystem.styles.FieldStyle
import com.towalong.app.designsystem.theme.TowAlong

/** One-time codes: a single real input drawn as [length] boxes, so paste and autofill keep working. */
@Composable
fun TowAlongCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    length: Int = 6,
    error: String? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val field = rememberSyncedTextFieldState(value, onValueChange)
    val typed = field.text
    BasicTextField(
        state = field,
        inputTransformation = DigitsOnly(length),
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        decorator = TextFieldDecorator {
            Column(verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
                TowAlongText(label, role = TextRole.Label)
                Row(horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm)) {
                    repeat(length) { index ->
                        val current = focused && index == typed.length.coerceAtMost(length - 1)
                        val focusColor = TowAlong.colors.focus
                        val highlight = if (current) Style { borderColor(focusColor) } else Style
                        Box(
                            Modifier.weight(1f).styleable(null, FieldStyle, highlight, if (error != null) FieldErrorStyle else Style),
                            contentAlignment = Alignment.Center,
                        ) {
                            TowAlongText(typed.getOrNull(index)?.toString().orEmpty(), role = TextRole.Title)
                        }
                    }
                }
                if (error != null) TowAlongText(error, role = TextRole.BodySmall, color = TowAlong.colors.danger)
            }
        },
    )
}
