package com.towalong.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Not when the screen is only being rebuilt: the press has already been acted on.
        if (savedInstanceState == null) openFrom(intent)
        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    /** A pressed notification carries the job it is about. */
    private fun openFrom(intent: Intent?) {
        intent?.getStringExtra("jobId")?.let(NotificationTaps::opened)
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
