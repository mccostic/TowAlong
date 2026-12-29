package com.towalong.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberWelcome(): Welcome {
    val context = LocalContext.current
    return remember(context) {
        val saved = context.getSharedPreferences("towalong", Context.MODE_PRIVATE)
        object : Welcome {
            override var isOver: Boolean
                get() = saved.getBoolean("welcomeOver", false)
                set(value) = saved.edit().putBoolean("welcomeOver", value).apply()
        }
    }
}
