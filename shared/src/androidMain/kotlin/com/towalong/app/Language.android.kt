package com.towalong.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.towalong.app.data.LanguageStore

@Composable
internal actual fun rememberLanguageStore(): LanguageStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("towalong", Context.MODE_PRIVATE)
        object : LanguageStore {
            override var saved: String?
                get() = preferences.getString("language", null)
                set(value) = preferences.edit().putString("language", value).apply()
        }
    }
}
