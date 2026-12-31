package com.towalong.app

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/** Prints a token to Logcat, to be registered once in the Firebase console. */
internal fun appCheckProvider(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
