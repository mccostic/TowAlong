package com.towalong.app.designsystem.styles

import androidx.compose.foundation.style.contentPaddingVertical
import androidx.compose.foundation.style.contentPaddingHorizontal
import androidx.compose.foundation.style.animate
import com.towalong.app.designsystem.theme.tokens
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.disabled
import androidx.compose.foundation.style.focused

/** The box around text inputs, selects and code fields. */
internal val FieldStyle = Style {
    shape(RoundedCornerShape(tokens.shapes.md))
    minHeight(tokens.sizes.controlLg)
    contentPaddingHorizontal(tokens.spacing.md)
    contentPaddingVertical(tokens.spacing.sm)
    background(tokens.colors.surface)
    borderWidth(tokens.sizes.focusBorder)
    borderColor(tokens.colors.borderStrong)
    focused { animate { borderColor(tokens.colors.focus) } }
    disabled { alpha(0.40f) }
}

internal val FieldErrorStyle = Style {
    borderColor(tokens.colors.danger)
    focused { borderColor(tokens.colors.danger) }
}
