@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import swiftPMImport.com.towalong.core.firebase.FIRApp
import swiftPMImport.com.towalong.core.firebase.FIRAuth
import swiftPMImport.com.towalong.core.firebase.GIDSignIn

/** Google sign-in and phone verification come back to the app through a URL. */
fun handleFirebaseUrl(url: NSURL): Boolean {
    if (FIRApp.defaultApp() == null) return false
    return GIDSignIn.sharedInstance.handleURL(url) || FIRAuth.auth().canHandleURL(url)
}

internal fun googleClientId(): String? = FIRApp.defaultApp()?.options?.clientID

/** `com.googleusercontent.apps.123-abc` for `123-abc.apps.googleusercontent.com`. */
internal fun reversed(clientId: String): String = clientId.split('.').reversed().joinToString(".")

/** Firebase's "encoded app ID", which phone verification's browser check returns to. */
internal fun appUrlScheme(): String = "app-" + FIRApp.defaultApp()?.options?.googleAppID.orEmpty().replace(':', '-')

internal fun hasUrlScheme(scheme: String): Boolean {
    val types = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleURLTypes") as? List<*> ?: return false
    return types.any { type -> ((type as? Map<*, *>)?.get("CFBundleURLSchemes") as? List<*>)?.contains(scheme) == true }
}
