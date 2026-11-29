package com.example.service

import com.example.di.appGraph

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.AppRole
import com.example.notifications.NotificationChannels
import com.example.reminders.MedicineAlarmScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.example.i18n.str

/**
 * After a reboot: restores medicine alarms and asks the person on the target phone to
 * reopen the app. Android does not allow microphone monitoring to start from boot
 * without the person opening the app, so we do not start it silently.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val prefs = context.appGraph().userPreferences()
        if (prefs.getStoredRole() == AppRole.MONITOR) {
            NotificationChannels.createAll(context)
            CaregiverAlertService.start(context)
            return
        }
        if (prefs.getStoredRole() != AppRole.TARGET || !prefs.hasMonitoringConsent()) return
        val deviceId = prefs.targetDeviceId.value
        if (deviceId.isBlank()) return

        NotificationChannels.createAll(context)
        // Starts without the microphone (Android does not allow it from boot), so messages,
        // calls and caregiver tools work at once; full monitoring resumes when the app opens.
        MonitoringService.start(context)
        showResumeNotification(context)

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val meds = withTimeoutOrNull(8_000L) { context.appGraph().deviceRepository().observeMedicines(deviceId).first() }
                if (meds != null) MedicineAlarmScheduler.scheduleAll(context, deviceId, meds)
            } finally {
                pending.finish()
            }
        }
    }

    private fun showResumeNotification(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val pi = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(context, NotificationChannels.ALERTS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.boot_title))
            .setContentText(str(R.string.boot_text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(4102, n) } catch (_: SecurityException) {}
    }
}
