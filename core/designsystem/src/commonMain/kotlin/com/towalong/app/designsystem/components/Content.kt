package com.towalong.app.designsystem.components

import androidx.compose.ui.semantics.contentDescription
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res
import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics

@Composable
fun TowAlongDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(TowAlong.sizes.hairline).background(TowAlong.colors.border))
}

/** Initials in a circle. Decorative: put the name in text beside it. */
@Composable
fun TowAlongAvatar(name: String, modifier: Modifier = Modifier) {
    val initials = name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
    Box(
        modifier.size(TowAlong.sizes.avatar).background(TowAlong.colors.primaryMuted, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        TowAlongText(initials, role = TextRole.Label, color = TowAlong.colors.onPrimaryMuted)
    }
}

/** One row of a list: leading picture, up to two lines of text, something at the end. */
@Composable
fun TowAlongListItem(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .defaultMinSize(minHeight = TowAlong.sizes.touchTarget)
            .padding(vertical = TowAlong.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            TowAlongText(title)
            if (supporting != null) TowAlongText(supporting, role = TextRole.BodySmall, muted = true)
        }
        trailing?.invoke()
    }
}

/** Five stars. With [onRate] null it only displays. */
@Composable
fun TowAlongRating(rating: Int, modifier: Modifier = Modifier, onRate: ((Int) -> Unit)? = null) {
    Row(modifier.selectableGroup()) {
        (1..5).forEach { star ->
            val icon = if (star <= rating) TowAlongIcons.StarFilled else TowAlongIcons.Star
            if (onRate == null) {
                TowAlongIcon(icon, if (star == 1) stringResource(Res.string.rating_stars, rating) else null, tint = TowAlong.colors.primary)
            } else {
                TowAlongIconButton(icon, stringResource(Res.string.rate_star, star), { onRate(star) })
            }
        }
    }
}

/** A company's average, as in "★ 4.8 (12)". [tenths] is the average times ten. */
@Composable
fun TowAlongRatingSummary(tenths: Int, count: Int, modifier: Modifier = Modifier) {
    if (count == 0) {
        TowAlongText(stringResource(Res.string.no_ratings), modifier, role = TextRole.BodySmall, muted = true)
        return
    }
    val spoken = stringResource(Res.string.rating_summary_spoken, tenths / 10, tenths % 10, count)
    Row(
        modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongIcon(TowAlongIcons.StarFilled, null, size = TowAlong.spacing.lg, tint = TowAlong.colors.primary)
        TowAlongText(stringResource(Res.string.rating_summary, tenths / 10, tenths % 10, count), role = TextRole.BodySmall)
    }
}
