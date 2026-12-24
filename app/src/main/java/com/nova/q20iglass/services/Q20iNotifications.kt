package com.nova.q20iglass.services

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nova.q20iglass.PopupActivity
import com.nova.q20iglass.R

object Q20iNotifications {
    const val CHANNEL_MONITOR = "q20i_monitor"
    const val CHANNEL_CONNECTION = "q20i_connection"
    const val NOTIFICATION_ID_CONNECT = 2002
    const val POPUP_REQUEST_CODE = 1003

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val monitor = NotificationChannel(
            CHANNEL_MONITOR,
            context.getString(R.string.channel_monitor_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.channel_monitor_description)
            setShowBadge(false)
        }
        val connection = NotificationChannel(
            CHANNEL_CONNECTION,
            context.getString(R.string.channel_connection_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.channel_connection_description)
        }
        manager.createNotificationChannel(monitor)
        manager.createNotificationChannel(connection)
    }

    fun popupIntent(context: Context, fromConnect: Boolean = false): Intent =
        Intent(context, PopupActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            if (fromConnect) putExtra(PopupActivity.EXTRA_FROM_CONNECT, true)
        }

    fun popupPendingIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context,
            POPUP_REQUEST_CODE,
            popupIntent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun monitorNotification(context: Context, title: String, text: String): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_headphones)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(popupPendingIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Shows the connection popup when overlay permission allows a background
     * activity start. Otherwise falls back to a tappable notification.
     */
    fun maybeShowConnectPopup(context: Context) {
        val appContext = context.applicationContext
        if (Settings.canDrawOverlays(appContext)) {
            val launched = runCatching { appContext.startActivity(popupIntent(appContext, true)) }.isSuccess
            if (launched) return
        }
        notifyConnected(appContext, Q20iBluetoothDefaults.DEFAULT_NAME)
    }

    fun notifyConnected(context: Context, deviceName: String) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_CONNECTION)
            .setSmallIcon(R.drawable.ic_headphones)
            .setContentTitle(context.getString(R.string.connect_notification_title))
            .setContentText(context.getString(R.string.connect_notification_text))
            .setContentIntent(popupPendingIntent(context))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_CONNECT, notification)
        }
    }
}

private object Q20iBluetoothDefaults {
    const val DEFAULT_NAME = "Anker Soundcore Q20i"
}
