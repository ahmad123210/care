package com.example.reminders

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.DeviceRepository
import com.example.notifications.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.example.i18n.str

/** Handles medicine reminder, follow-up check, and "taken" actions on the target phone. */
class MedicineAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val med = MedicineAlarmScheduler.medicineFrom(intent)
        if (med.id.isBlank() || med.deviceId.isBlank()) return
        val pending = goAsync()
        val repo = DeviceRepository()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    MedicineAlarmScheduler.ACTION_REMIND -> {
                        showReminder(context, med)
                        // Daily repeat: schedule tomorrow's reminder and check.
                        MedicineAlarmScheduler.schedule(context, med.deviceId, med, forceTomorrow = true)
                    }
                    MedicineAlarmScheduler.ACTION_CHECK -> {
                        val fresh = repo.getMedicine(med.deviceId, med.id)
                        if (fresh != null && !fresh.isTakenToday) {
                            repo.reportMissedMedicine(med.deviceId, fresh)
                        }
                    }
                    MedicineAlarmScheduler.ACTION_TAKEN -> {
                        repo.markMedicineTaken(med.deviceId, med.id)
                        repo.notifyCompletion(med.deviceId, str(R.string.took_medicine, med.name))
                        NotificationManagerCompat.from(context).cancel(notificationId(med.id))
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private fun showReminder(context: Context, med: com.example.data.model.MedicineSchedule) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val takenIntent = MedicineAlarmScheduler.intentFor(context, MedicineAlarmScheduler.ACTION_TAKEN, med.deviceId, med)
        val takenPi = PendingIntent.getBroadcast(
            context, MedicineAlarmScheduler.requestCode(MedicineAlarmScheduler.ACTION_TAKEN, med.id), takenIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPi = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = str(R.string.dose_and_time, med.dosage.ifBlank { str(R.string.as_prescribed) }, med.formattedTime)
        val n = NotificationCompat.Builder(context, NotificationChannels.MEDICINE)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(str(R.string.medicine_time_notif, med.name))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openPi)
            .setAutoCancel(true)
            .addAction(0, str(R.string.medicine_taken_action), takenPi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId(med.id), n)
        } catch (_: SecurityException) {}

        if (med.isAutoSpeech) {
            SpokenReminder.speak(context.applicationContext, str(R.string.medicine_spoken, med.name, med.dosage))
        }
    }

    private fun notificationId(medId: String) = 7000 + (medId.hashCode() and 0xFFF)
}
