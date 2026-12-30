package com.towalong.app.firebase

import com.towalong.app.core.firebase.R
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.app.Notification
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await

private val token = MutableStateFlow<String?>(null)

internal actual fun messagingSdk(): MessagingSdk = object : MessagingSdk {
    override val platform = "ANDROID"
    override val tokens: Flow<String> = token.onStart {
        try {
            FirebaseMessaging.getInstance().register().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // No Play services or no network yet; it registers on a later launch.
        }
    }.filterNotNull()
}

/**
 * Android shows a notification message by itself while the app is in the background. While it is open
 * the message arrives here instead, and is shown the same way.
 */
class PushService : FirebaseMessagingService() {
    override fun onRegistered(installationId: String) {
        token.value = installationId
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU
        ) {
            return
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.notification_channel_jobs), NotificationManager.IMPORTANCE_HIGH))
        val open = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        manager.notify(
            message.messageId.hashCode(),
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(applicationInfo.icon)
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private companion object {
        const val CHANNEL = "jobs"
    }
}
