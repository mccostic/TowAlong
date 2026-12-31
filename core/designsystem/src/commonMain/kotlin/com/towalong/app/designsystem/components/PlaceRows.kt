package com.towalong.app.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** Closes on the left, names the step in the middle. */
@Composable
fun TowAlongSheetHeader(title: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(horizontal = TowAlong.spacing.sm), contentAlignment = Alignment.Center) {
        TowAlongIconButton(TowAlongIcons.Close, stringResource(Res.string.close), onClose, Modifier.align(Alignment.CenterStart))
        TowAlongText(title, role = TextRole.Title, maxLines = 1)
    }
}

/** A choice with an icon in front that stands out from the list under it. */
@Composable
fun TowAlongActionRow(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TowAlong.sizes.controlLg),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongIcon(icon, null, tint = TowAlong.colors.primary)
        TowAlongText(text, role = TextRole.Subtitle, color = TowAlong.colors.primary)
    }
}

/** A search result: its name, where that is, and how far. The part of the name matching [match] stands out. */
@Composable
fun TowAlongPlaceRow(
    name: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    match: String = "",
    distance: String? = null,
) {
    val start = if (match.isBlank()) -1 else name.indexOf(match.trim(), ignoreCase = true)
    val highlight = SpanStyle(color = TowAlong.colors.primary)
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = TowAlong.sizes.controlLg).padding(vertical = TowAlong.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongIcon(TowAlongIcons.Pin, null, tint = TowAlong.colors.contentMuted)
        Column(Modifier.weight(1f)) {
            BasicText(
                buildAnnotatedString {
                    append(name)
                    if (start >= 0) addStyle(highlight, start, start + match.trim().length)
                },
                style = TowAlong.typography.body.copy(color = TowAlong.colors.content),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (detail.isNotEmpty()) TowAlongText(detail, role = TextRole.BodySmall, muted = true, maxLines = 1)
        }
        if (distance != null) TowAlongText(distance, role = TextRole.BodySmall, muted = true)
    }
}
