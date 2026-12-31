package com.towalong.app.maps

import androidx.compose.runtime.Composable

/** Whose maps the app is built to use: the map drawn, the places searched and the roads followed. */
enum class MapProvider {
    MAPBOX, GOOGLE;

    companion object {
        /** Mapbox unless it says Google. */
        fun named(name: String?): MapProvider = if (name?.trim().equals("google", ignoreCase = true)) GOOGLE else MAPBOX
    }
}

/** [key] draws the map, and [servicesKey] searches and routes over HTTP. Mapbox uses one token for both. */
data class MapsConfig(
    val provider: MapProvider = MapProvider.MAPBOX,
    val key: String? = null,
    val servicesKey: String? = key,
)

/** What the app was built with. */
@Composable
expect fun rememberMapsConfig(): MapsConfig
