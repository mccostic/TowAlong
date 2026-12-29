package com.towalong.app.maps

import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.Router
import com.towalong.app.data.TownPlaces
import io.ktor.client.HttpClient
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

/** Without a Mapbox [token], places are the built-in towns. */
fun mapsModule(token: String?) = module {
    if (token == null) {
        single { TownPlaces } binds arrayOf(PlaceSearch::class, Router::class)
    } else {
        single { Mapbox(HttpClient(), token) } binds arrayOf(PlaceSearch::class, Router::class)
    }
    single<DeviceLocation> { deviceLocation() }
    viewModelOf(::PlaceViewModel)
}
