package com.towalong.app.designsystem.components

import androidx.compose.ui.window.DialogProperties

internal actual fun edgeToEdgeDialog(): DialogProperties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
