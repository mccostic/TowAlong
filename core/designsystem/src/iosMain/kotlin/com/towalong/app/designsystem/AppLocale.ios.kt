package com.towalong.app.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import platform.Foundation.NSUserDefaults

/** A change to a static local recomposes everything under it, which is what rewords the screen. */
private val LocalLanguage = staticCompositionLocalOf { "" }

/** Where iOS, and so Compose resources, look for the app's preferred languages. */
private const val LANGUAGES = "AppleLanguages"

@Composable
actual fun ProvideAppLanguage(tag: String?, content: @Composable () -> Unit) {
    val defaults = NSUserDefaults.standardUserDefaults
    if (tag == null) defaults.removeObjectForKey(LANGUAGES) else defaults.setObject(listOf(tag), LANGUAGES)
    CompositionLocalProvider(LocalLanguage provides tag.orEmpty(), content = content)
}
