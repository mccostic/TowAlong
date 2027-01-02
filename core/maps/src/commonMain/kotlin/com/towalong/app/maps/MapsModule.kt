package com.towalong.app.maps

import com.towalong.app.data.DeviceLocation
import com.towalong.app.data.PlaceSearch
import com.towalong.app.data.Router
import com.towalong.app.data.TownPlaces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module

/** Without a key, places are the built-in towns. */
fun mapsModule(config: MapsConfig) = module {
    val key = config.servicesKey
    when {
        key == null -> single { TownPlaces } binds arrayOf(PlaceSearch::class, Router::class)

        config.provider == MapProvider.GOOGLE ->
            single { GoogleMapsServices(get(), get(), key) } binds arrayOf(PlaceSearch::class, Router::class)

        else -> single { Mapbox(get(), get(), key) } binds arrayOf(PlaceSearch::class, Router::class)
    }
    single<MapEngine> { mapEngine(config) }
    single<DeviceLocation> { deviceLocation() }
    single { RoutePlanner(get(), get()) }
    single { TruckSharer(get(), get(), get(), ::followLocation, CoroutineScope(SupervisorJob() + Dispatchers.Main)) }
    viewModelOf(::PlaceViewModel)
}
