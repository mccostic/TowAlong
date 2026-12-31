package com.towalong.app.designsystem.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.style.rememberUpdatedStyleState
import androidx.compose.foundation.style.styleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.towalong.app.designsystem.styles.CardVariant
import com.towalong.app.designsystem.theme.TowAlong

/** Groups related content. With [onClick] the whole card is one button. */
@Composable
fun TowAlongCard(
    modifier: Modifier = Modifier,
    variant: CardVariant = CardVariant.Outlined,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val state = rememberUpdatedStyleState(interactions) {}
    val click = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(interactions, indication = null, role = Role.Button, onClick = onClick)
    }
    Column(
        modifier.fillMaxWidth().then(click).styleable(state, variant.style),
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        content = content,
    )
}
