package com.towalong.app.firebase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize
import platform.Foundation.NSBundle

/** True when GoogleService-Info.plist is in the app. Starting Firebase without it would crash. */
fun startFirebase(): Boolean {
    if (NSBundle.mainBundle.pathForResource("GoogleService-Info", "plist") == null) return false
    if (Firebase.apps().isEmpty()) Firebase.initialize()
    return true
}
