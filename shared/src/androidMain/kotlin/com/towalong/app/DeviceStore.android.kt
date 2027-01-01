package com.towalong.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.towalong.app.data.KeyValueStore

@Composable
internal actual fun rememberDeviceStore(): KeyValueStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("towalong", Context.MODE_PRIVATE)
        object : KeyValueStore {
            override fun get(key: String): String? = preferences.getString(key, null)

            override fun set(key: String, value: String) = preferences.edit().putString(key, value).apply()
        }
    }
}
