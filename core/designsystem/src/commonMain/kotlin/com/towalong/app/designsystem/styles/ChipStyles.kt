package com.towalong.app.designsystem.styles

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.animate
import androidx.compose.foundation.style.contentPaddingHorizontal
import androidx.compose.foundation.style.disabled
import androidx.compose.foundation.style.focused
import androidx.compose.foundation.style.pressed
import androidx.compose.foundation.style.selected
import com.towalong.app.designsystem.theme.tokens

internal val ChipStyle = Style {
    shape(RoundedCornerShape(tokens.shapes.full))
    minHeight(tokens.sizes.controlSm)
    minWidth(tokens.sizes.chipMinWidth)
    contentPaddingHorizontal(tokens.spacing.md)
    borderWidth(tokens.sizes.focusBorder)
    borderColor(tokens.colors.borderStrong)
    background(tokens.colors.surface)
    selected {
        animate {
            background(tokens.colors.primaryMuted)
            borderColor(tokens.colors.primary)
        }
    }
    pressed { animate { alpha(0.80f) } }
    focused { borderColor(tokens.colors.focus) }
    disabled { alpha(0.40f) }
}
