package com.towalong.app.data

import com.towalong.app.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val KEY = "language"

/** The language chosen for this device, kept as a language tag. It outlives signing out. */
class LanguageSettings(private val store: KeyValueStore? = null) {
    private val chosen = MutableStateFlow(AppLanguage.entries.find { it.tag == store?.get(KEY) })

    /** Null until one is chosen, and until then the app is in the phone's language. */
    val language: StateFlow<AppLanguage?> = chosen.asStateFlow()

    fun choose(language: AppLanguage) {
        store?.set(KEY, language.tag)
        chosen.value = language
    }
}
