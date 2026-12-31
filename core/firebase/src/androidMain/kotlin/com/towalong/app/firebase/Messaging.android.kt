package com.towalong.app.firebase

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.towalong.app.core.firebase.R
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
        createJobsChannel(this)
        val jobId = message.data["jobId"]
        val open = packageManager.getLaunchIntentForPackage(packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?.apply { if (jobId != null) putExtra("jobId", jobId) }
            // Each job has its own, or one notification's press would open another's job.
            ?.let {
                PendingIntent.getActivity(this, jobId.hashCode(), it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            }

        @SuppressLint("DiscouragedApi")
        val icon = resources.getIdentifier("ic_notification", "drawable", packageName)
        getSystemService(NotificationManager::class.java).notify(
            message.messageId.hashCode(),
            Notification.Builder(this, CHANNEL)
                .setSmallIcon(if (icon != 0) icon else applicationInfo.icon)
                .setContentTitle(notification.title)
                .setContentText(notification.body)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

private const val CHANNEL = "jobs"

/** Made ahead of time too, so that what arrives while the app is closed is shown as prominently. */
fun createJobsChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(CHANNEL, context.getString(R.string.notification_channel_jobs), NotificationManager.IMPORTANCE_HIGH),
    )
}
