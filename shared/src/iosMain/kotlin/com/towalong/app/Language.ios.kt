package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.towalong.app.data.LanguageStore
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun rememberLanguageStore(): LanguageStore = remember {
    object : LanguageStore {
        override var saved: String?
            get() = NSUserDefaults.standardUserDefaults.stringForKey("language")
            set(value) = NSUserDefaults.standardUserDefaults.setObject(value, "language")
    }
}
