package com.towalong.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.towalong.app.firebase.startFirebase

@Composable
internal actual fun rememberFirebaseStarted(): Boolean = remember { startFirebase() }
