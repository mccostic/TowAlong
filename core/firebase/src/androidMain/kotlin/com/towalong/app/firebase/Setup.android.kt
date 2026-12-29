package com.towalong.app.firebase

import android.content.Context
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps

/** True when the app was built with google-services.json, which initialises Firebase by itself. */
fun startFirebase(context: Context): Boolean = Firebase.apps(context).isNotEmpty()
