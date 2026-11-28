package com.example

import com.example.reminders.MedicineAlarmScheduler
import com.example.util.TelemetryData
import com.example.util.TelemetryUploadPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class TelemetryUploadPolicyTest {

    private val quiet = TelemetryData(currentDb = 30, batteryPct = 80)

    @Test
    fun firstSampleIsUploaded() {
        assertTrue(TelemetryUploadPolicy().shouldUpload(quiet, 65, 1_000L))
    }

    @Test
    fun unchangedSamplesWaitForHeartbeat() {
        val p = TelemetryUploadPolicy(heartbeatMs = 30_000L)
        p.shouldUpload(quiet, 65, 0L)
        assertFalse(p.shouldUpload(quiet, 65, 500L))
        assertFalse(p.shouldUpload(quiet, 65, 29_000L))
        assertTrue(p.shouldUpload(quiet, 65, 30_000L))
    }

    @Test
    fun fallIsUploadedImmediately() {
        val p = TelemetryUploadPolicy()
        p.shouldUpload(quiet, 65, 0L)
        assertTrue(p.shouldUpload(quiet.copy(isFallDetected = true, movementStatus = "سقوط مفاجئ!"), 65, 500L))
    }

    @Test
    fun loudSoundIsThrottled() {
        val p = TelemetryUploadPolicy(loudRepeatMs = 10_000L)
        val loud = quiet.copy(currentDb = 80)
        p.shouldUpload(quiet, 65, 0L)
        assertTrue(p.shouldUpload(loud, 65, 500L))
        assertFalse(p.shouldUpload(loud, 65, 1_000L))
        assertTrue(p.shouldUpload(loud, 65, 10_600L))
    }

    @Test
    fun soundLogHasCooldown() {
        val p = TelemetryUploadPolicy(soundLogCooldownMs = 60_000L)
        val loud = quiet.copy(currentDb = 80)
        assertTrue(p.shouldLogSound(loud, 65, 0L))
        assertFalse(p.shouldLogSound(loud, 65, 30_000L))
        assertTrue(p.shouldLogSound(loud, 65, 60_000L))
        assertFalse(p.shouldLogSound(quiet, 65, 200_000L))
    }

    @Test
    fun lowBatteryReportedOnce() {
        val p = TelemetryUploadPolicy()
        val low = quiet.copy(batteryPct = 10)
        assertTrue(p.shouldReportLowBattery(low, 15))
        assertFalse(p.shouldReportLowBattery(low, 15))
        assertFalse(p.shouldReportLowBattery(low.copy(isCharging = true), 15))
        assertTrue(p.shouldReportLowBattery(low, 15))
    }

    @Test
    fun medicineTriggerIsLaterTodayOrTomorrow() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 10, 9, 0, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val later = MedicineAlarmScheduler.nextTriggerAt(14, 30, takenToday = false, now = now)
        assertEquals(5 * 3600_000L + 30 * 60_000L, later - now)

        val earlier = MedicineAlarmScheduler.nextTriggerAt(8, 0, takenToday = false, now = now)
        assertEquals(23 * 3600_000L, earlier - now)

        val taken = MedicineAlarmScheduler.nextTriggerAt(14, 30, takenToday = true, now = now)
        assertEquals(29 * 3600_000L + 30 * 60_000L, taken - now)
    }
}
