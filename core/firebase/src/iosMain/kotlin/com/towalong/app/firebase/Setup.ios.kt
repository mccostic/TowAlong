package com.towalong.app.firebase

import kotlin.experimental.ExperimentalNativeApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSBundle
import swiftPMImport.com.towalong.core.firebase.FIRApp
import swiftPMImport.com.towalong.core.firebase.FIRAppCheck
import swiftPMImport.com.towalong.core.firebase.FIRAppCheckDebugProviderFactory
import swiftPMImport.com.towalong.core.firebase.FIRAppCheckProviderFactoryProtocol
import swiftPMImport.com.towalong.core.firebase.FIRDeviceCheckProviderFactory

/** True when GoogleService-Info.plist is in the app. Starting Firebase without it would crash. */
@OptIn(ExperimentalForeignApi::class)
fun startFirebase(): Boolean {
    if (NSBundle.mainBundle.pathForResource("GoogleService-Info", "plist") == null) return false
    if (FIRApp.defaultApp() == null) {
        // Set before Firebase starts, or it is not used.
        FIRAppCheck.setAppCheckProviderFactory(appCheckProvider())
        FIRApp.configure()
    }
    return true
}

/** Apple vouches for a release on a real device. A debug build prints a token to register in the console. */
@OptIn(ExperimentalNativeApi::class, ExperimentalForeignApi::class)
private fun appCheckProvider(): FIRAppCheckProviderFactoryProtocol =
    if (Platform.isDebugBinary) FIRAppCheckDebugProviderFactory() else FIRDeviceCheckProviderFactory()
