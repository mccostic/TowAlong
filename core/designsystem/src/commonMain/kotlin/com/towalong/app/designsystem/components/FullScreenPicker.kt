package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong

private const val PLACEHOLDER_ROWS = 10

/**
 * A choice from a long list, over the whole screen. Search stays out of the way until its icon is pressed;
 * it opens by itself when there is a [message] saying the list couldn't be had. With [custom], what was
 * typed can itself be chosen.
 */
@Composable
internal fun <T> FullScreenPicker(
    title: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    loading: Boolean,
    message: String?,
    custom: ((String) -> T)?,
) {
    var searching by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    LaunchedEffect(message) { if (message != null) searching = true }
    val typed = filter.trim()
    val shown = options.filter { optionLabel(it).contains(typed, ignoreCase = true) }
    val offerTyped = custom != null && typed.isNotEmpty() && options.none { optionLabel(it).equals(typed, ignoreCase = true) }

    Dialog(onDismissRequest = onDismiss, properties = edgeToEdgeDialog()) {
        CompositionLocalProvider(LocalContentColor provides TowAlong.colors.content) {
            Column(
                Modifier.fillMaxSize().background(TowAlong.colors.background).safeDrawingPadding()
                    .semantics { paneTitle = title },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = TowAlong.spacing.sm, vertical = TowAlong.spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TowAlongIconButton(TowAlongIcons.Back, "Back", onDismiss)
                    TowAlongText(title, Modifier.weight(1f), role = TextRole.Title, maxLines = 1)
                    TowAlongIconButton(
                        if (searching) TowAlongIcons.Close else TowAlongIcons.Search,
                        if (searching) "Close search" else "Search",
                        {
                            searching = !searching
                            filter = ""
                        },
                    )
                }
                TowAlongDivider()
                Column(Modifier.widthIn(max = TowAlong.sizes.contentMaxWidth).fillMaxWidth().padding(horizontal = TowAlong.spacing.lg)) {
                    if (searching) {
                        val focus = remember { FocusRequester() }
                        // Someone who asked to search wants to type; someone shown a failure should read it first.
                        LaunchedEffect(Unit) { if (message == null) focus.requestFocus() }
                        TowAlongTextField(
                            filter, { filter = it }, "Search",
                            Modifier.padding(top = TowAlong.spacing.md).focusRequester(focus),
                            placeholder = "Type to search", leadingIcon = TowAlongIcons.Search, showLabel = false,
                        )
                    }
                    if (message != null) {
                        TowAlongText(message, Modifier.padding(top = TowAlong.spacing.md), role = TextRole.BodySmall, muted = true)
                    }
                    if (loading) {
                        TowAlongLoading(Modifier.padding(top = TowAlong.spacing.sm), spacing = TowAlong.spacing.xs) {
                            repeat(PLACEHOLDER_ROWS) {
                                TowAlongSkeletonListItem(it)
                                TowAlongDivider()
                            }
                        }
                    } else if (shown.isEmpty() && !offerTyped && message == null) {
                        TowAlongEmptyState(TowAlongIcons.Search, "Nothing found", "Try another spelling.")
                    } else {
                        LazyColumn(Modifier.fillMaxWidth()) {
                            if (offerTyped) {
                                item {
                                    TowAlongListItem(
                                        "Use \"$typed\"",
                                        Modifier.padding(vertical = TowAlong.spacing.xs),
                                        onClick = { onSelect(custom(typed)) },
                                    )
                                    TowAlongDivider()
                                }
                            }
                            itemsIndexed(shown) { index, option ->
                                TowAlongListItem(
                                    optionLabel(option),
                                    Modifier.padding(vertical = TowAlong.spacing.xs),
                                    onClick = { onSelect(option) },
                                    trailing = { if (option == selected) TowAlongIcon(TowAlongIcons.Check, "Selected") },
                                )
                                if (index < shown.lastIndex) TowAlongDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
