package com.towalong.app.designsystem.styles

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.style.Style
import androidx.compose.foundation.style.StyleScope
import androidx.compose.foundation.style.animate
import androidx.compose.foundation.style.contentPaddingHorizontal
import androidx.compose.foundation.style.disabled
import androidx.compose.foundation.style.focused
import androidx.compose.foundation.style.hovered
import androidx.compose.foundation.style.pressed
import androidx.compose.foundation.style.then
import androidx.compose.ui.graphics.Color
import com.towalong.app.designsystem.theme.tokens
import com.towalong.app.designsystem.tokens.TowAlongColors

private fun StyleScope.controlShape() {
    shape(RoundedCornerShape(tokens.shapes.md))
    borderWidth(tokens.sizes.focusBorder)
    borderColor(Color.Transparent)
}

private val Interaction = Style {
    hovered { animate { alpha(0.92f) } }
    pressed { animate { alpha(0.80f) } }
    disabled { alpha(0.40f) }
    focused { borderColor(tokens.colors.focus) }
}

enum class ButtonVariant(internal val style: Style, internal val content: TowAlongColors.() -> Color) {
    Primary(
        Style {
            controlShape()
            background(tokens.colors.primary)
        } then Interaction,
        { onPrimary },
    ),
    Secondary(
        Style {
            controlShape()
            background(tokens.colors.primaryMuted)
        } then Interaction,
        { onPrimaryMuted },
    ),
    Outline(
        Style {
            controlShape()
            background(tokens.colors.surface)
        } then Interaction then Style {
            borderColor(tokens.colors.borderStrong)
            focused { borderColor(tokens.colors.focus) }
        },
        { content },
    ),
    Ghost(
        Style {
            controlShape()
            hovered { background(tokens.colors.surfaceMuted) }
        } then Interaction,
        { primary },
    ),
    Destructive(
        Style {
            controlShape()
            background(tokens.colors.danger)
        } then Interaction,
        { onDanger },
    ),
}

enum class ButtonSize(internal val style: Style) {
    Small(
        Style {
            minHeight(tokens.sizes.controlSm)
            contentPaddingHorizontal(tokens.spacing.md)
        },
    ),
    Medium(
        Style {
            minHeight(tokens.sizes.controlMd)
            contentPaddingHorizontal(tokens.spacing.lg)
        },
    ),
    Large(
        Style {
            minHeight(tokens.sizes.controlLg)
            contentPaddingHorizontal(tokens.spacing.xl)
        },
    ),
}
