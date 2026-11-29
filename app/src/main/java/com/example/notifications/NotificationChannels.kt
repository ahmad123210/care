package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.i18n.str
import com.example.R

/** Notification channels used by the app. */
object NotificationChannels {
    const val MONITORING = "monitoring_status"
    const val ALERTS = "care_alerts"
    const val MESSAGES = "care_messages"
    const val MEDICINE = "medicine_reminders"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val alarmAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        nm.createNotificationChannels(
            listOf(
                NotificationChannel(MONITORING, str(R.string.ch_monitoring), NotificationManager.IMPORTANCE_LOW).apply {
                    description = str(R.string.ch_monitoring_desc)
                    setShowBadge(false)
                },
                NotificationChannel(ALERTS, str(R.string.ch_alerts), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = str(R.string.ch_alerts_desc)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs)
                    setBypassDnd(true)
                },
                NotificationChannel(MESSAGES, str(R.string.ch_messages), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = str(R.string.ch_messages_desc)
                },
                NotificationChannel(MEDICINE, str(R.string.ch_medicine), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = str(R.string.ch_medicine_desc)
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), alarmAttrs)
                }
            )
        )
    }
}
