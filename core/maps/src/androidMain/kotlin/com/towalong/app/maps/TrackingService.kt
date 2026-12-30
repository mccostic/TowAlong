package com.towalong.app.maps

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

private const val CHANNEL = "truck-location"
private const val ID = 71
private const val NAME = "channel"
private const val TITLE = "title"
private const val TEXT = "text"

/**
 * Keeps the app running, and allowed to read the location, while the driver is in another app. Its notification
 * is how they know it is doing so. The reading itself is [followLocation]'s.
 */
class TrackingService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) return START_NOT_STICKY
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, intent.getStringExtra(NAME), NotificationManager.IMPORTANCE_LOW),
        )
        // Refused if the permission has just been taken away; the job goes on without it.
        runCatching { startForeground(ID, notification(intent), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION) }
            .onFailure { stopSelf() }
        return START_NOT_STICKY
    }

    @SuppressLint("DiscouragedApi")
    private fun notification(intent: Intent): Notification {
        // The app's own icon for it, when it has one.
        val icon = resources.getIdentifier("ic_notification", "drawable", packageName)
        val open = packageManager.getLaunchIntentForPackage(packageName)
            ?.let { PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE) }
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(if (icon != 0) icon else android.R.drawable.ic_menu_mylocation)
            .setContentTitle(intent.getStringExtra(TITLE))
            .setContentText(intent.getStringExtra(TEXT))
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    internal companion object {
        /** Only allowed while the app is in front, which it is when a driver starts on a job. */
        fun start(context: Context, notice: TrackingNotice) {
            val intent = Intent(context, TrackingService::class.java)
                .putExtra(NAME, notice.channel)
                .putExtra(TITLE, notice.title)
                .putExtra(TEXT, notice.text)
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TrackingService::class.java))
        }
    }
}
