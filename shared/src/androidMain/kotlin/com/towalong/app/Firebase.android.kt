package com.towalong.app

import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.towalong.app.firebase.attachActivity
import com.towalong.app.firebase.startFirebase

@Composable
internal actual fun rememberFirebaseStarted(): Boolean {
    val context = LocalContext.current.applicationContext
    val activity = LocalActivity.current
    SideEffect { activity?.let(::attachActivity) }
    return remember { startFirebase(context) }
}
