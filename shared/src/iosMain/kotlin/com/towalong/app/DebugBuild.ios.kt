package com.towalong.app

import androidx.compose.runtime.Composable
import kotlin.experimental.ExperimentalNativeApi

@OptIn(ExperimentalNativeApi::class)
@Composable
internal actual fun rememberIsDebugBuild(): Boolean = Platform.isDebugBinary
