package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.styles.FieldStyle
import com.towalong.app.designsystem.theme.TowAlong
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

/** Pick one of many. Opens a sheet, with a filter box once the list is long. */
@Composable
fun <T> TowAlongSelect(
    label: String,
    options: List<T>,
    selected: T?,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Choose",
) {
    var open by remember { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) {}

    Column(
        modifier.fillMaxWidth().clickable(interactions, indication = null, role = Role.DropdownList) { open = true },
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.xs),
    ) {
        TowAlongText(label, role = TextRole.Label)
        Row(Modifier.fillMaxWidth().styleable(state, FieldStyle), verticalAlignment = Alignment.CenterVertically) {
            TowAlongText(selected?.let(optionLabel) ?: placeholder, Modifier.weight(1f), muted = selected == null)
            TowAlongIcon(TowAlongIcons.ChevronDown, null, tint = TowAlong.colors.contentMuted)
        }
    }

    if (open) {
        var filter by remember { mutableStateOf("") }
        TowAlongBottomSheet(label, onDismiss = { open = false }) {
            if (options.size > 8) TowAlongTextField(filter, { filter = it }, "Search")
            LazyColumn {
                items(options.filter { optionLabel(it).contains(filter.trim(), ignoreCase = true) }) { option ->
                    TowAlongListItem(
                        optionLabel(option),
                        onClick = {
                            open = false
                            onSelect(option)
                        },
                        trailing = { if (option == selected) TowAlongIcon(TowAlongIcons.Check, "Selected") },
                    )
                }
            }
        }
    }
}
