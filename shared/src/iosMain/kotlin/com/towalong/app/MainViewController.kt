package com.towalong.app

import androidx.compose.ui.window.ComposeUIViewController
import com.towalong.app.firebase.handleFirebaseUrl
import platform.Foundation.NSURL

// Swift calls it by this name.
@Suppress("ktlint:standard:function-naming", "FunctionNaming")
fun MainViewController() = ComposeUIViewController { App() }

/** Called by the app for every URL it is opened with. */
fun handleOpenUrl(url: NSURL): Boolean = handleFirebaseUrl(url)
