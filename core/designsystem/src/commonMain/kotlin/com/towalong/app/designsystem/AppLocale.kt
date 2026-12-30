package com.towalong.app.designsystem

import androidx.compose.runtime.Composable

/**
 * Shows [content] in the language [tag] names, or the phone's if null. Changing it rewords what is on screen
 * without losing where the person was.
 */
@Composable
expect fun ProvideAppLanguage(tag: String?, content: @Composable () -> Unit)
