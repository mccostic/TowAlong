@file:OptIn(ExperimentalForeignApi::class)

package com.towalong.app.firebase

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import platform.darwin.NSObject
import swiftPMImport.com.towalong.core.firebase.FIRMessaging
import swiftPMImport.com.towalong.core.firebase.FIRMessagingDelegateProtocol

private val token = MutableStateFlow<String?>(null)

/**
 * FCM has a token only once Apple has issued the phone an APNs one, so wait to be told rather than ask.
 * The SDK holds its delegate weakly, hence a property that lives as long as the app.
 */
private val tokenReceiver = object : NSObject(), FIRMessagingDelegateProtocol {
    override fun messaging(messaging: FIRMessaging, didReceiveRegistrationToken: String?) {
        token.value = didReceiveRegistrationToken
    }
}

internal actual fun messagingSdk(): MessagingSdk {
    FIRMessaging.messaging().delegate = tokenReceiver
    return object : MessagingSdk {
        override val platform = "IOS"
        override val tokens: Flow<String> = token.filterNotNull()
    }
}
