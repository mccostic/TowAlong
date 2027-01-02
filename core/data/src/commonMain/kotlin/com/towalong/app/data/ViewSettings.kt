package com.towalong.app.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val KEY = "jobsView"
private const val MAP = "map"
private const val STOPS_KEY = "stopsView"
private const val ASKED_KEY = "askedToRate"

/** More than anyone has waiting to be rated. */
private const val ASKED_KEPT = 50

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

    private var asked = store?.get(ASKED_KEY).orEmpty().split(",").filter { it.isNotEmpty() }

    /** Whether the customer has already been shown the question of how [jobId] went. */
    fun askedToRate(jobId: String): Boolean = jobId in asked

    fun rememberAskedToRate(jobIds: List<String>) {
        asked = (asked + jobIds).distinct().takeLast(ASKED_KEPT)
        store?.set(ASKED_KEY, asked.joinToString(","))
    }

    fun showJobsOnMap(value: Boolean) {
        store?.set(KEY, if (value) MAP else "list")
        onMap.value = value
    }
}
