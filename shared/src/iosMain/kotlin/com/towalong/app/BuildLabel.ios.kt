package com.towalong.app

import androidx.compose.runtime.Composable
import platform.Foundation.NSBundle

@Composable
internal actual fun rememberBuildLabel(): String? {
    val bundle = NSBundle.mainBundle
    val version = bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: return null
    val build = bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String ?: return null
    return "$version($build)"
}
