package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.towalong.app.designsystem.theme.TowAlong

/** Where someone is in a task of [count] steps: a dot for each, joined up as they are reached. */
@Composable
fun TowAlongStepper(current: Int, count: Int, title: String, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Step ${current + 1} of $count: $title" },
        verticalArrangement = Arrangement.spacedBy(TowAlong.spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            repeat(count) { step ->
                val reached = if (step <= current) TowAlong.colors.primary else TowAlong.colors.border
                if (step > 0) Box(Modifier.weight(1f).height(2.dp).background(reached))
                Box(Modifier.size(if (step == current) 16.dp else 12.dp).background(reached, CircleShape))
            }
        }
        TowAlongText("Step ${current + 1} of $count", role = TextRole.Caption, muted = true)
        TowAlongText(title, role = TextRole.Title)
    }
}
