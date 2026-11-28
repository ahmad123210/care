package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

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
                NotificationChannel(MONITORING, "حالة المراقبة", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "إشعار دائم يوضح أن المراقبة تعمل على هذا الهاتف"
                    setShowBadge(false)
                },
                NotificationChannel(ALERTS, "تنبيهات عاجلة", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "سقوط، نداء عاجل، انقطاع الجهاز، بطارية منخفضة"
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAttrs)
                    setBypassDnd(true)
                },
                NotificationChannel(MESSAGES, "الرسائل والطلبات", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "رسائل وطلبات من الطفل أو المريض"
                },
                NotificationChannel(MEDICINE, "مواعيد الأدوية", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "تذكير بموعد الدواء على هاتف المريض"
                    setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), alarmAttrs)
                }
            )
        )
    }
}
