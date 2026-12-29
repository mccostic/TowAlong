package com.towalong.app.firebase

import android.app.Activity
import android.content.Context
import com.google.firebase.FirebaseApp
import com.towalong.app.model.AppError
import java.lang.ref.WeakReference

internal lateinit var appContext: Context

/** True when the app was built with google-services.json, which initialises Firebase by itself. */
fun startFirebase(context: Context): Boolean {
    appContext = context.applicationContext
    return FirebaseApp.getApps(appContext).isNotEmpty()
}

private var currentActivity = WeakReference<Activity>(null)

/** Phone verification and Google's chooser both need the screen they are shown over. */
fun attachActivity(activity: Activity) {
    currentActivity = WeakReference(activity)
}

internal fun requireActivity(): Activity =
    currentActivity.get() ?: throw FirebaseFailure(AppError.Unexpected("No screen to sign in from"))
