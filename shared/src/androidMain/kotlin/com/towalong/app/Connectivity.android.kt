package com.towalong.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Validated means Android has actually got through, not merely that the phone has joined a network. */
private val NetworkCapabilities?.reachesInternet: Boolean
    get() = this?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

@Composable
internal actual fun rememberIsOnline(attempt: Int): Boolean {
    val context = LocalContext.current.applicationContext
    val manager = remember { context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    var online by remember(attempt) { mutableStateOf(manager.getNetworkCapabilities(manager.activeNetwork).reachesInternet) }
    DisposableEffect(manager, attempt) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                online = networkCapabilities.reachesInternet
            }

            override fun onLost(network: Network) {
                online = false
            }
        }
        manager.registerDefaultNetworkCallback(callback)
        onDispose { manager.unregisterNetworkCallback(callback) }
    }
    return online
}
