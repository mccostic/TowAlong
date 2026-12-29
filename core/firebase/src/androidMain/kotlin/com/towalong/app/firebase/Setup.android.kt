package com.towalong.app.firebase

import android.content.Context
import com.google.firebase.FirebaseApp

internal lateinit var appContext: Context

/** True when the app was built with google-services.json, which initialises Firebase by itself. */
fun startFirebase(context: Context): Boolean {
    appContext = context.applicationContext
    return FirebaseApp.getApps(appContext).isNotEmpty()
}
