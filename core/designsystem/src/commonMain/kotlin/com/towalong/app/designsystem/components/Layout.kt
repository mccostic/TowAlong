package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/** The frame of the app: background, content colour, and an optional bar above and below. */
@Composable
fun TowAlongScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides TowAlong.colors.content) {
        Column(modifier.fillMaxSize().background(TowAlong.colors.background)) {
            topBar()
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            bottomBar()
        }
    }
}

/** The one place a screen's title lives. */
@Composable
fun TowAlongTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    /** At the far end, such as a [TowAlongViewSwitch]. */
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().defaultMinSize(minHeight = TowAlong.sizes.controlLg).padding(horizontal = TowAlong.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) TowAlongIconButton(TowAlongIcons.Back, stringResource(Res.string.back), onBack)
            TowAlongText(title, Modifier.weight(1f).padding(horizontal = TowAlong.spacing.sm), role = TextRole.Title, maxLines = 1)
            if (action != null) Box(Modifier.padding(end = TowAlong.spacing.sm)) { action() }
        }
        TowAlongDivider()
    }
}

data class BottomBarItem(val label: String, val icon: ImageVector)

@Composable
fun TowAlongBottomBar(items: List<BottomBarItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(TowAlong.colors.surface)) {
        TowAlongDivider()
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            items.forEachIndexed { index, item ->
                val on = index == selectedIndex
                val color = if (on) TowAlong.colors.primary else TowAlong.colors.contentMuted
                Column(
                    Modifier.weight(1f)
                        .selectable(on, role = Role.Tab) { onSelect(index) }
                        .padding(vertical = TowAlong.spacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.background(if (on) TowAlong.colors.primaryMuted else Color.Transparent, CircleShape)
                            .padding(horizontal = TowAlong.spacing.lg, vertical = TowAlong.spacing.xs),
                    ) {
                        TowAlongIcon(item.icon, null, tint = color)
                    }
                    TowAlongText(item.label, role = TextRole.Caption, color = color)
                }
            }
        }
    }
}

/**
 * The scrolling, width-limited column a screen's content goes in.
 *
 * A form's buttons go in [actions], never at the end of [content]: they stay at the bottom of the screen, and
 * above the keyboard, however long or short the form is. Put the form's error there too, where it is seen.
 */
@Composable
fun TowAlongScreen(
    modifier: Modifier = Modifier,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    /** For a screen with only a message to show: it sits in the middle, and still scrolls if it doesn't fit. */
    centered: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            contentAlignment = if (centered) Alignment.Center else Alignment.TopCenter,
        ) {
            ScreenColumn(content = content)
        }
        if (actions != null) ScreenColumn(Arrangement.spacedBy(TowAlong.spacing.sm), actions)
    }
}

@Composable
internal fun ScreenColumn(
    arrangement: Arrangement.Vertical = Arrangement.spacedBy(TowAlong.spacing.md),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.widthIn(max = TowAlong.sizes.contentMaxWidth).fillMaxWidth().padding(TowAlong.spacing.lg),
        verticalArrangement = arrangement,
        content = content,
    )
}
