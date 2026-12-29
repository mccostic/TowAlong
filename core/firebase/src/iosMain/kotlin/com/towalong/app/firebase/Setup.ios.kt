package com.towalong.app.firebase

import platform.Foundation.NSBundle
import swiftPMImport.com.towalong.core.firebase.FIRApp

/** True when GoogleService-Info.plist is in the app. Starting Firebase without it would crash. */
fun startFirebase(): Boolean {
    if (NSBundle.mainBundle.pathForResource("GoogleService-Info", "plist") == null) return false
    if (FIRApp.defaultApp() == null) FIRApp.configure()
    return true
}
