package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.towalong.app.designsystem.theme.TowAlong

/** A box that opens something to fill it in. Empty, it shows [placeholder]; [label] is for screen readers. */
@Composable
fun TowAlongPickerBox(label: String, value: String?, placeholder: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(TowAlong.shapes.md)
    Row(
        modifier.fillMaxWidth().clip(shape).background(TowAlong.colors.surface)
            .border(TowAlong.sizes.focusBorder, TowAlong.colors.borderStrong, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .heightIn(min = TowAlong.sizes.controlLg)
            .padding(horizontal = TowAlong.spacing.md, vertical = TowAlong.spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TowAlongText(value ?: placeholder, muted = value == null, maxLines = 1)
        if (value == null) TowAlongIcon(TowAlongIcons.ChevronRight, null, tint = TowAlong.colors.contentMuted)
    }
}

/**
 * Where from and where to, as one unit: a dot, a dotted line and a pin beside two boxes, with a button that
 * swaps them.
 */
@Composable
fun TowAlongRouteFields(
    fromLabel: String,
    from: String?,
    fromPlaceholder: String,
    onFrom: () -> Unit,
    toLabel: String,
    to: String?,
    toPlaceholder: String,
    onTo: () -> Unit,
    onSwap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs)) {
            Box(
                Modifier.size(TowAlong.sizes.icon).border(TowAlong.sizes.focusBorder, TowAlong.colors.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(TowAlong.spacing.sm).background(TowAlong.colors.primary, CircleShape))
            }
            repeat(3) { Box(Modifier.size(TowAlong.spacing.xs).background(TowAlong.colors.borderStrong, CircleShape)) }
            TowAlongIcon(TowAlongIcons.Pin, null, tint = TowAlong.colors.danger)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm)) {
            TowAlongPickerBox(fromLabel, from, fromPlaceholder, onFrom)
            TowAlongPickerBox(toLabel, to, toPlaceholder, onTo)
        }
        TowAlongIconButton(TowAlongIcons.Swap, "Swap", onSwap)
    }
}
