package com.towalong.app.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.styles.FieldStyle
import com.towalong.app.designsystem.theme.TowAlong
import org.jetbrains.compose.resources.stringResource
import towalong.core.designsystem.generated.resources.*
import towalong.core.designsystem.generated.resources.Res

/**
 * Pick one of many. Opens a sheet, with a filter box once the list is long. With [custom], what is typed
 * in that box can itself be chosen, for when the list lacks it or failed to load. With [fullScreen] the
 * list takes the whole screen, for long or slowly loading lists.
 */
@Composable
fun <T> TowAlongSelect(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = stringResource(Res.string.choose),
    enabled: Boolean = true,
    loading: Boolean = false,
    message: String? = null,
    custom: ((String) -> T)? = null,
    onOpen: () -> Unit = {},
    fullScreen: Boolean = false,
    title: String = stringResource(Res.string.choose_field, label.lowercase()),
) {
    var open by remember { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) { it.isEnabled = enabled }

    Column(
        modifier.fillMaxWidth().clickable(interactions, indication = null, enabled = enabled, role = Role.DropdownList) {
            open = true
            onOpen()
        },
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs),
    ) {
        TowAlongText(label, role = TextRole.Label)
        Row(Modifier.fillMaxWidth().styleable(state, FieldStyle), verticalAlignment = Alignment.CenterVertically) {
            TowAlongText(selected?.let(optionLabel) ?: placeholder, Modifier.weight(1f), muted = selected == null)
            TowAlongIcon(TowAlongIcons.ChevronDown, null, tint = TowAlong.colors.contentMuted)
        }
    }

    if (open && fullScreen) {
        FullScreenPicker(
            title, options, selected, optionLabel,
            onSelect = {
                open = false
                onSelect(it)
            },
            onDismiss = { open = false },
            loading = loading, message = message, custom = custom,
        )
    } else if (open) {
        var filter by remember { mutableStateOf("") }
        TowAlongBottomSheet(title, onDismiss = { open = false }) {
            val typed = filter.trim()
            if (custom != null || options.size > 8) TowAlongTextField(filter, { filter = it }, stringResource(Res.string.search))
            if (loading) TowAlongLoading { repeat(4) { TowAlongSkeletonListItem(it) } }
            if (message != null) TowAlongText(message, role = TextRole.BodySmall, muted = true)
            LazyColumn {
                if (custom != null && typed.isNotEmpty() && options.none { optionLabel(it).equals(typed, ignoreCase = true) }) {
                    item {
                        TowAlongListItem(
                            stringResource(Res.string.use_typed, typed),
                            onClick = {
                                open = false
                                onSelect(custom(typed))
                            },
                        )
                    }
                }
                items(options.filter { optionLabel(it).contains(typed, ignoreCase = true) }) { option ->
                    TowAlongListItem(
                        optionLabel(option),
                        onClick = {
                            open = false
                            onSelect(option)
                        },
                        trailing = { if (option == selected) TowAlongIcon(TowAlongIcons.Check, stringResource(Res.string.selected)) },
                    )
                }
            }
        }
    }
}
