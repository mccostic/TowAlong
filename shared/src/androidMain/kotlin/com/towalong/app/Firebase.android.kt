package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.towalong.app.firebase.startFirebase

@Composable
internal actual fun rememberFirebaseStarted(): Boolean {
    val context = LocalContext.current.applicationContext
    return remember { startFirebase(context) }
}
