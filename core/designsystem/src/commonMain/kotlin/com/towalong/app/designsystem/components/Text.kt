package com.towalong.app.designsystem.components

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong

enum class TextRole { Display, Headline, Title, Subtitle, Body, BodySmall, Label, Caption }

/** All text in the app. Colour follows the surface it sits on unless [color] or [muted] says otherwise. */
@Composable
fun TowAlongText(
    text: String,
    modifier: Modifier = Modifier,
    role: TextRole = TextRole.Body,
    muted: Boolean = false,
    color: Color = Color.Unspecified,
    align: TextAlign = TextAlign.Unspecified,
    maxLines: Int = Int.MAX_VALUE,
    /** Heavier than the role's own weight, for a heading that has to stand out at a smaller size. */
    bold: Boolean = false,
) {
    val type = TowAlong.typography
    val style = when (role) {
        TextRole.Display -> type.display
        TextRole.Headline -> type.headline
        TextRole.Title -> type.title
        TextRole.Subtitle -> type.subtitle
        TextRole.Body -> type.body
        TextRole.BodySmall -> type.bodySmall
        TextRole.Label -> type.label
        TextRole.Caption -> type.caption
    }
    val resolved = when {
        color != Color.Unspecified -> color
        muted -> TowAlong.colors.contentMuted
        else -> LocalContentColor.current
    }
    val isHeading = role <= TextRole.Subtitle
    BasicText(
        text = text,
        modifier = if (isHeading) modifier.semantics { heading() } else modifier,
        style = style.copy(color = resolved, textAlign = align, fontWeight = if (bold) FontWeight.Bold else style.fontWeight),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}
