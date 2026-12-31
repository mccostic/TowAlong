package com.towalong.app.designsystem.styles

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.StyleScope
import androidx.compose.foundation.style.animate
import androidx.compose.foundation.style.contentPadding
import androidx.compose.foundation.style.focused
import androidx.compose.foundation.style.pressed
import androidx.compose.ui.graphics.Color
import com.towalong.app.designsystem.theme.tokens

private fun StyleScope.cardBase() {
    shape(RoundedCornerShape(tokens.shapes.lg))
    contentPadding(tokens.spacing.lg)
    borderWidth(tokens.sizes.focusBorder)
    borderColor(Color.Transparent)
    pressed { animate { alpha(0.85f) } }
    focused { borderColor(tokens.colors.focus) }
}

enum class CardVariant(internal val style: Style) {
    Outlined(
        Style {
            cardBase()
            background(tokens.colors.surface)
            borderColor(tokens.colors.border)
            focused { borderColor(tokens.colors.focus) }
        },
    ),
    Filled(
        Style {
            cardBase()
            background(tokens.colors.surfaceMuted)
        },
    ),
    Highlighted(
        Style {
            cardBase()
            background(tokens.colors.primaryMuted)
        },
    ),
}
