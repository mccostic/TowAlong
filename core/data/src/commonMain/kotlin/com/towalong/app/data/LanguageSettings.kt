package com.towalong.app.data

import com.towalong.app.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the choice is remembered on the device: a language tag, or nothing to follow the phone. */
interface LanguageStore {
    var saved: String?
}

/** The language chosen for this device. It outlives signing out. */
class LanguageSettings(private val store: LanguageStore? = null) {
    private val chosen = MutableStateFlow(AppLanguage.entries.find { it.tag == store?.saved } ?: AppLanguage.SYSTEM)
    val language: StateFlow<AppLanguage> = chosen.asStateFlow()

    fun choose(language: AppLanguage) {
        store?.saved = language.tag
        chosen.value = language
    }
}
