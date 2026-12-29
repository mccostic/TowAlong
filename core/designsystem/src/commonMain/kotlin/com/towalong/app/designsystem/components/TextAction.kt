package com.towalong.app.designsystem.components

import com.towalong.app.designsystem.theme.TowAlong
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

/** Makes a short piece of text tappable with a full-size touch area. */
@Composable
internal fun Modifier.textAction(onClick: () -> Unit): Modifier =
    clickable(role = Role.Button, onClick = onClick)
        .defaultMinSize(TowAlong.sizes.touchTarget, TowAlong.sizes.touchTarget)
        .wrapContentSize()
