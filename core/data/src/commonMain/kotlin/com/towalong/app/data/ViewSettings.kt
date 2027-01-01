package com.towalong.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val KEY = "jobsView"
private const val MAP = "map"

/** How this device likes things shown. */
class ViewSettings(private val store: KeyValueStore? = null) {
    private val onMap = MutableStateFlow(store?.get(KEY) == MAP)

    /** Open jobs as a map rather than a list; a list until chosen otherwise. */
    val jobsOnMap: StateFlow<Boolean> = onMap.asStateFlow()

    fun showJobsOnMap(value: Boolean) {
        store?.set(KEY, if (value) MAP else "list")
        onMap.value = value
    }
}
