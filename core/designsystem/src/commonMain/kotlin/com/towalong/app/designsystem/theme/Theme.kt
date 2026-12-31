package com.towalong.app.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.style.StyleScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.towalong.app.designsystem.tokens.DarkColors
import com.towalong.app.designsystem.tokens.LightColors
import com.towalong.app.designsystem.tokens.TowAlongColors
import com.towalong.app.designsystem.tokens.TowAlongMotion
import com.towalong.app.designsystem.tokens.TowAlongShapes
import com.towalong.app.designsystem.tokens.TowAlongSizes
import com.towalong.app.designsystem.tokens.TowAlongSpacing
import com.towalong.app.designsystem.tokens.TowAlongTypography

@Immutable
data class TowAlongTokens(
    val colors: TowAlongColors = LightColors,
    val typography: TowAlongTypography = TowAlongTypography(),
    val spacing: TowAlongSpacing = TowAlongSpacing(),
    val shapes: TowAlongShapes = TowAlongShapes(),
    val sizes: TowAlongSizes = TowAlongSizes(),
    val motion: TowAlongMotion = TowAlongMotion(),
)

internal val LocalTokens = staticCompositionLocalOf { TowAlongTokens() }

/** The colour text and icons take unless told otherwise; each surface sets its own. */
val LocalContentColor = compositionLocalOf { LightColors.content }

@Composable
fun TowAlongTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val tokens = remember(darkTheme) { TowAlongTokens(colors = if (darkTheme) DarkColors else LightColors) }
    CompositionLocalProvider(
        LocalTokens provides tokens,
        LocalContentColor provides tokens.colors.content,
        content = content,
    )
}

/** Token access in composables: `TowAlong.colors.primary`. */
object TowAlong {
    val colors: TowAlongColors
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.colors
    val typography: TowAlongTypography
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.typography
    val spacing: TowAlongSpacing
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.spacing
    val shapes: TowAlongShapes
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.shapes
    val sizes: TowAlongSizes
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.sizes
    val motion: TowAlongMotion
        @Composable @ReadOnlyComposable
        get() = LocalTokens.current.motion
}

// Token access inside a Style { } block. It reads when the style is applied, so a theme switch is picked up.
internal val StyleScope.tokens: TowAlongTokens get() = LocalTokens.currentValue

/** A content colour that depends on the theme, resolved in composition. */
internal typealias ColorToken = TowAlongColors.() -> Color
