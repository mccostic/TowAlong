package com.towalong.app.mvi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/** Delivers one-off effects only while the screen is visible, so none are lost in the background. */
@Composable
fun <E : Any> CollectEffects(effects: Flow<E>, onEffect: suspend (E) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val handler by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Immediate dispatch: nothing can cancel us between receiving an effect and handling it.
            withContext(Dispatchers.Main.immediate) {
                effects.collect { handler(it) }
            }
        }
    }
}
