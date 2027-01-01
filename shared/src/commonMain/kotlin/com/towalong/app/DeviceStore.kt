package com.towalong.app

import androidx.compose.runtime.Composable
import com.towalong.app.data.KeyValueStore

@Composable
internal expect fun rememberDeviceStore(): KeyValueStore
