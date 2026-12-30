package com.towalong.app.designsystem

import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale

/** A change to a static local recomposes everything under it, which is what rewords the screen. */
private val LocalLanguage = staticCompositionLocalOf { "" }

@Composable
actual fun ProvideAppLanguage(tag: String?, content: @Composable () -> Unit) {
    val locale = tag?.let(Locale::forLanguageTag) ?: Resources.getSystem().configuration.locales[0]
    // Compose resources read the default locale.
    Locale.setDefault(locale)
    val current = LocalConfiguration.current
    val configuration = remember(current, locale) { Configuration(current).apply { setLocale(locale) } }
    CompositionLocalProvider(LocalConfiguration provides configuration, LocalLanguage provides locale.language, content = content)
}
