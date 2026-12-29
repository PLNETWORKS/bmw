package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.R
import com.example.ui.alert.CriticalAlertActivity

object AlarmNotificationHelper {
    const val CHANNEL_CRITICAL_ALARM = "alerta_cierres_critical_v1"
    const val CHANNEL_ENGINE_STATUS = "alerta_cierres_engine_v1"
    const val NOTIFICATION_ID_CRITICAL = 9101

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return

            val alarmChannel = NotificationChannel(
                CHANNEL_CRITICAL_ALARM,
                context.getString(R.string.notif_channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_alarm_desc)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableVibration(true)
                runCatching {
                    enableLights(true)
                    lightColor = 0xFFFF1744.toInt()
                }
                // Audio is managed directly at 100% STREAM_ALARM by CriticalAlarmService MediaPlayer
                setSound(
                    null,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            manager.createNotificationChannel(alarmChannel)

            val serviceChannel = NotificationChannel(
                CHANNEL_ENGINE_STATUS,
                context.getString(R.string.notif_channel_service_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notif_channel_service_desc)
            }
            manager.createNotificationChannel(serviceChannel)
        }
    }

    fun buildCriticalFullScreenNotification(
        context: Context,
        alertTitle: String,
        lotteriesText: String,
        fullScreenActivityIntent: Intent
    ): Notification {
        ensureChannels(context)

        val fullScreenPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_CRITICAL,
            fullScreenActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_CRITICAL_ALARM)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(alertTitle)
            .setContentText(lotteriesText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(lotteriesText))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .setContentIntent(fullScreenPendingIntent)
            .setColor(0xFFB71C1C.toInt())
            .setLights(0xFFFF1744.toInt(), 320, 240)
            .build()
    }
}
