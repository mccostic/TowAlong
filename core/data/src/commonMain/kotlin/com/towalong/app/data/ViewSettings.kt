package com.towalong.app.data

private const val KEY = "jobsView"
private const val MAP = "map"

/** How this device likes things shown. */
class ViewSettings(private val store: KeyValueStore? = null) {
    private var onMap = store?.get(KEY) == MAP

    /** Open jobs as a map rather than a list; a list until chosen otherwise. */
    var jobsOnMap: Boolean
        get() = onMap
        set(value) {
            onMap = value
            store?.set(KEY, if (value) MAP else "list")
        }
}
