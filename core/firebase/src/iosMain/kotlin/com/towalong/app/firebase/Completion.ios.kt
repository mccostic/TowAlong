package com.towalong.app.firebase

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSError

/** Turns an Objective-C completion handler into a suspend function. */
internal suspend fun <T> awaitCompletion(translate: (NSError) -> FirebaseFailure, start: (done: (T?, NSError?) -> Unit) -> Unit): T? =
    suspendCancellableCoroutine { continuation ->
        start { value, error ->
            if (error != null) continuation.resumeWithException(translate(error)) else continuation.resume(value)
        }
    }
