package com.towalong.app

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck

class TowAlongApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Before anything talks to Firebase. There is nothing to protect in demo mode.
        if (FirebaseApp.getApps(this).isNotEmpty()) {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(appCheckProvider())
        }
    }
}
