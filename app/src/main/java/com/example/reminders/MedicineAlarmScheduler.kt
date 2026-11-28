package com.example.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.data.model.MedicineSchedule
import java.util.Calendar

/**
 * Schedules medicine reminders on the target phone with AlarmManager, plus a
 * follow-up check 30 minutes later that alerts caregivers if the dose was not confirmed.
 */
object MedicineAlarmScheduler {
    private const val TAG = "MedicineAlarms"
    private const val PREFS = "medicine_alarms"
    private const val KEY_IDS = "scheduled_ids"
    const val CHECK_DELAY_MS = 30 * 60 * 1000L

    const val ACTION_REMIND = "com.example.action.MEDICINE_REMIND"
    const val ACTION_CHECK = "com.example.action.MEDICINE_CHECK"
    const val ACTION_TAKEN = "com.example.action.MEDICINE_TAKEN"

    const val EXTRA_DEVICE_ID = "deviceId"
    const val EXTRA_MED_ID = "medId"
    const val EXTRA_NAME = "name"
    const val EXTRA_DOSAGE = "dosage"
    const val EXTRA_HOUR = "hour"
    const val EXTRA_MINUTE = "minute"
    const val EXTRA_SPEAK = "speak"

    /** Next time [hour]:[minute] occurs after [now]; skips today if the dose was already taken. */
    fun nextTriggerAt(hour: Int, minute: Int, takenToday: Boolean, now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (takenToday || cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        return cal.timeInMillis
    }

    fun scheduleAll(context: Context, deviceId: String, medicines: List<MedicineSchedule>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previous = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        val current = medicines.map { it.id }.toSet()
        (previous - current).forEach { cancel(context, it) }
        medicines.forEach { schedule(context, deviceId, it) }
        prefs.edit().putStringSet(KEY_IDS, current).apply()
    }

    fun schedule(context: Context, deviceId: String, med: MedicineSchedule, forceTomorrow: Boolean = false) {
        if (med.id.isBlank()) return
        val at = nextTriggerAt(med.timeHour, med.timeMinute, med.isTakenToday || forceTomorrow)
        setAlarm(context, at, pending(context, ACTION_REMIND, deviceId, med))
        setAlarm(context, at + CHECK_DELAY_MS, pending(context, ACTION_CHECK, deviceId, med))
    }

    fun cancel(context: Context, medId: String) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        for (action in listOf(ACTION_REMIND, ACTION_CHECK)) {
            val pi = PendingIntent.getBroadcast(
                context, requestCode(action, medId),
                Intent(context, MedicineAlarmReceiver::class.java).setAction(action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
            )
            if (pi != null) am.cancel(pi)
        }
    }

    fun intentFor(context: Context, action: String, deviceId: String, med: MedicineSchedule): Intent =
        Intent(context, MedicineAlarmReceiver::class.java)
            .setAction(action)
            .putExtra(EXTRA_DEVICE_ID, deviceId)
            .putExtra(EXTRA_MED_ID, med.id)
            .putExtra(EXTRA_NAME, med.name)
            .putExtra(EXTRA_DOSAGE, med.dosage)
            .putExtra(EXTRA_HOUR, med.timeHour)
            .putExtra(EXTRA_MINUTE, med.timeMinute)
            .putExtra(EXTRA_SPEAK, med.isAutoSpeech)

    fun medicineFrom(intent: Intent): MedicineSchedule = MedicineSchedule(
        id = intent.getStringExtra(EXTRA_MED_ID) ?: "",
        deviceId = intent.getStringExtra(EXTRA_DEVICE_ID) ?: "",
        name = intent.getStringExtra(EXTRA_NAME) ?: "",
        dosage = intent.getStringExtra(EXTRA_DOSAGE) ?: "",
        timeHour = intent.getIntExtra(EXTRA_HOUR, 8),
        timeMinute = intent.getIntExtra(EXTRA_MINUTE, 0),
        isAutoSpeech = intent.getBooleanExtra(EXTRA_SPEAK, true)
    )

    fun requestCode(action: String, medId: String): Int = (action + medId).hashCode()

    private fun pending(context: Context, action: String, deviceId: String, med: MedicineSchedule): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode(action, med.id), intentFor(context, action, deviceId, med),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun setAlarm(context: Context, at: Long, pi: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        try {
            val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
            if (exact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                // Without the exact-alarm permission the system may delay it by a few minutes.
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm refused, using inexact", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
