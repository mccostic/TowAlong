package com.towalong.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import com.towalong.app.designsystem.theme.LocalContentColor
import com.towalong.app.designsystem.theme.TowAlong

/** A step that takes the whole screen and is left with Back. [title] is what screen readers announce. */
@Composable
fun TowAlongFullScreen(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = edgeToEdgeDialog()) {
        CompositionLocalProvider(LocalContentColor provides TowAlong.colors.content) {
            Column(
                Modifier.fillMaxSize().background(TowAlong.colors.background).safeDrawingPadding()
                    .semantics { paneTitle = title },
                content = content,
            )
        }
    }
}
