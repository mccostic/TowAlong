package com.towalong.app.data

import com.towalong.app.model.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Where the choice is remembered on the device, as a language tag. */
interface LanguageStore {
    var saved: String?
}

/** The language chosen for this device. It outlives signing out. */
class LanguageSettings(private val store: LanguageStore? = null) {
    private val chosen = MutableStateFlow(AppLanguage.entries.find { it.tag == store?.saved })

    /** Null until one is chosen, and until then the app is in the phone's language. */
    val language: StateFlow<AppLanguage?> = chosen.asStateFlow()

    fun choose(language: AppLanguage) {
        store?.saved = language.tag
        chosen.value = language
    }
}
