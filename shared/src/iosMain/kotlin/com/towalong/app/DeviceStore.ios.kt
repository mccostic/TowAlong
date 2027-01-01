package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.towalong.app.data.KeyValueStore
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun rememberDeviceStore(): KeyValueStore = remember {
    object : KeyValueStore {
        override fun get(key: String): String? = NSUserDefaults.standardUserDefaults.stringForKey(key)

        override fun set(key: String, value: String) = NSUserDefaults.standardUserDefaults.setObject(value, key)
    }
}
