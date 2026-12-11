package com.example.utils

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Manages GymPulse local notification channels and delivers reminder notifications
 * when POST_NOTIFICATIONS permission is granted (Android 13+).
 */
object NotificationHelper {

    const val CHANNEL_ID_REMINDERS = "gympulse_reminders"
    const val CHANNEL_ID_APP_UPDATES = "gymchal_app_updates"
    const val EXTRA_OPEN_APP_UPDATES = "extra_open_app_updates"
    private const val APP_UPDATE_NOTIFICATION_ID = 9101
    private const val CHANNEL_NAME = "GymChal Reminders & Club Alerts"
    private const val CHANNEL_DESC = "Attendance streak nudges, daily protein reminders, and membership expiry alerts."
    private const val UPDATES_CHANNEL_NAME = "GymChal App Updates"
    private const val UPDATES_CHANNEL_DESC = "Alerts when a new GymChal release is available or ready to install."

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            if (manager.getNotificationChannel(CHANNEL_ID_REMINDERS) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID_REMINDERS,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = CHANNEL_DESC
                }
                manager.createNotificationChannel(channel)
            }
            if (manager.getNotificationChannel(CHANNEL_ID_APP_UPDATES) == null) {
                val updateChannel = NotificationChannel(
                    CHANNEL_ID_APP_UPDATES,
                    UPDATES_CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = UPDATES_CHANNEL_DESC
                }
                manager.createNotificationChannel(updateChannel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_REMINDERS)
            .setSmallIcon(R.drawable.ic_qr_entrance)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        }.getOrDefault(false)
    }

    fun showAppUpdateNotification(
        context: Context,
        version: String,
        summary: String,
        isReadyToInstall: Boolean = false
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return false

        val title = if (isReadyToInstall) {
            "GymChal v$version Ready to Install"
        } else {
            "GymChal Update Available (v$version)"
        }
        val body = summary.ifBlank {
            if (isReadyToInstall) {
                "Verified update package is ready. Tap to complete installation."
            } else {
                "A newer version of GymChal is available on GitHub Releases. Tap to download and install."
            }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_APP_UPDATES, true)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            APP_UPDATE_NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_APP_UPDATES)
            .setSmallIcon(R.drawable.ic_qr_entrance)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(APP_UPDATE_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }
}
