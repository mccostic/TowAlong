package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * One end of a journey, or the only place wanted. [label] is for screen readers. Without [onType] the row
 * is a button that shows [value]; with it, a field holding what is being typed.
 */
data class RouteStop(
    val label: String,
    val value: String?,
    val placeholder: String,
    val onClick: () -> Unit,
    val onType: ((String) -> Unit)? = null,
    /** The field being filled in: it takes the keyboard. */
    val active: Boolean = false,
    val onClear: (() -> Unit)? = null,
    val onMap: (() -> Unit)? = null,
    /** Something else about this place, at the end of its row, pressed by itself. Not shown while typing. */
    val trailing: (@Composable () -> Unit)? = null,
)

/**
 * The places of a journey in one card, joined by a line. [highlighted] draws the card as being edited;
 * [floating], for one over a map, lifts it with a shadow instead of outlining it.
 */
@Composable
fun TowAlongRouteCard(stops: List<RouteStop>, modifier: Modifier = Modifier, highlighted: Boolean = false, floating: Boolean = false) {
    val shape = RoundedCornerShape(TowAlong.shapes.lg)
    val edge = if (floating) {
        Modifier.shadow(TowAlong.spacing.xs, shape)
    } else {
        val color = if (highlighted) TowAlong.colors.primary else TowAlong.colors.borderStrong
        Modifier.border(TowAlong.sizes.focusBorder, color, shape)
    }
    Column(
        modifier.fillMaxWidth().then(edge).clip(shape).background(TowAlong.colors.surface).padding(horizontal = TowAlong.spacing.md),
    ) {
        stops.forEachIndexed { index, stop ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StopMarker(
                    if (index == 0) TowAlong.colors.primary else TowAlong.colors.content,
                    lineAbove = index > 0,
                    lineBelow = index < stops.lastIndex,
                )
                Column(Modifier.weight(1f)) {
                    StopRow(stop)
                    if (index < stops.lastIndex) TowAlongDivider()
                }
            }
        }
    }
}

@Composable
private fun StopMarker(color: Color, lineAbove: Boolean, lineBelow: Boolean) {
    val line = TowAlong.colors.content
    val stroke = TowAlong.sizes.focusBorder
    Box(
        Modifier.width(TowAlong.sizes.icon).fillMaxHeight().drawBehind {
            val middle = size.width / 2
            if (lineAbove) drawLine(line, Offset(middle, 0f), Offset(middle, size.height / 2), stroke.toPx())
            if (lineBelow) drawLine(line, Offset(middle, size.height / 2), Offset(middle, size.height), stroke.toPx())
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(TowAlong.sizes.icon).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Box(Modifier.size(TowAlong.spacing.sm).background(TowAlong.colors.surface, CircleShape))
        }
    }
}

@Composable
private fun StopRow(stop: RouteStop) {
    val base = Modifier.fillMaxWidth().heightIn(min = TowAlong.sizes.controlLg)
    val onType = stop.onType
    if (onType == null) {
        Row(base, Arrangement.spacedBy(TowAlong.spacing.sm), Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).heightIn(min = TowAlong.sizes.controlLg)
                    .clickable(role = Role.Button, onClick = stop.onClick).semantics { contentDescription = stop.label },
                contentAlignment = Alignment.CenterStart,
            ) {
                TowAlongText(stop.value ?: stop.placeholder, muted = stop.value == null, maxLines = 1)
            }
            stop.trailing?.invoke()
        }
        return
    }
    val field = rememberSyncedTextFieldState(stop.value.orEmpty(), onType)
    val focus = remember { FocusRequester() }
    LaunchedEffect(stop.active) { if (stop.active) focus.requestFocus() }
    Row(
        base,
        horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            state = field,
            modifier = Modifier.weight(1f).focusRequester(focus)
                .onFocusChanged { if (it.isFocused && !stop.active) stop.onClick() }
                .semantics { contentDescription = stop.label },
            textStyle = TowAlong.typography.body.copy(color = TowAlong.colors.content),
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(TowAlong.colors.primary),
            decorator = { input ->
                Box {
                    if (field.text.isEmpty()) TowAlongText(stop.placeholder, muted = true, maxLines = 1)
                    input()
                }
            },
        )
        stop.onClear?.let { TowAlongFieldAction(TowAlongIcons.Close, stringResource(Res.string.clear), it) }
        stop.onMap?.let { TowAlongFieldAction(TowAlongIcons.Pin, stringResource(Res.string.choose_on_map), it) }
    }
}
