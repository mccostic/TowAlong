package com.towalong.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val KEY = "jobsView"
private const val MAP = "map"
private const val STOPS_KEY = "stopsView"

/** How this device likes things shown. */
class ViewSettings(private val store: KeyValueStore? = null) {
    private val onMap = MutableStateFlow(store?.get(KEY) == MAP)

    /** Open jobs as a map rather than a list; a list until chosen otherwise. */
    val jobsOnMap: StateFlow<Boolean> = onMap.asStateFlow()

    private val mapOfStops = MutableStateFlow(store?.get(STOPS_KEY) != "list")

    /** A truck's stops as a map rather than a list; a map until chosen otherwise. */
    val stopsOnMap: StateFlow<Boolean> = mapOfStops.asStateFlow()

    fun showStopsOnMap(value: Boolean) {
        store?.set(STOPS_KEY, if (value) MAP else "list")
        mapOfStops.value = value
    }

    fun showJobsOnMap(value: Boolean) {
        store?.set(KEY, if (value) MAP else "list")
        onMap.value = value
    }
}
