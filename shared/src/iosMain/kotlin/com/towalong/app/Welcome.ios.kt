package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSUserDefaults

@Composable
internal actual fun rememberWelcome(): Welcome = remember {
    object : Welcome {
        override var isOver: Boolean
            get() = NSUserDefaults.standardUserDefaults.boolForKey("welcomeOver")
            set(value) = NSUserDefaults.standardUserDefaults.setBool(value, "welcomeOver")
    }
}
