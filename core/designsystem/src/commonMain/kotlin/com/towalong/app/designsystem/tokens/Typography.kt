package com.towalong.app.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** A 1.2 scale from 16sp. Change [family] to load a brand font. */
@Immutable
data class TowAlongTypography(val family: FontFamily = FontFamily.Default) {
    private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = family, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

    val display = style(33, 40, FontWeight.Bold)
    val headline = style(28, 36, FontWeight.Bold)
    val title = style(23, 30, FontWeight.SemiBold)
    val subtitle = style(19, 26, FontWeight.SemiBold)
    val body = style(16, 24)
    val bodySmall = style(14, 20)
    val label = style(14, 20, FontWeight.Medium)
    val caption = style(12, 16, FontWeight.Medium)
}
