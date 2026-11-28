package com.example.util

import kotlin.math.abs

/**
 * Decides when target-phone telemetry is worth sending to Firestore.
 *
 * Sensors are sampled every 500 ms, but writing every sample costs ~170k writes a day
 * per device. Instead we upload on meaningful changes, immediately on alarms,
 * and otherwise once per heartbeat interval.
 */
class TelemetryUploadPolicy(
    private val heartbeatMs: Long = 30_000L,
    private val loudRepeatMs: Long = 10_000L,
    private val soundLogCooldownMs: Long = 60_000L
) {
    private var lastUploadAt = NEVER
    private var lastLoudUploadAt = NEVER
    private var lastSoundLogAt = NEVER
    private var last: TelemetryData? = null
    private var lowBatteryReported = false

    /** True when this sample should be written to the device document. */
    fun shouldUpload(t: TelemetryData, soundThresholdDb: Int, now: Long): Boolean {
        val prev = last
        val loud = t.currentDb > soundThresholdDb
        val upload = when {
            prev == null -> true
            t.isFallDetected && !prev.isFallDetected -> true
            !t.isFallDetected && prev.isFallDetected -> true
            loud && now - lastLoudUploadAt >= loudRepeatMs -> true
            !loud && prev.currentDb > soundThresholdDb -> true
            t.isCrying != prev.isCrying -> true
            t.movementStatus != prev.movementStatus -> true
            t.isCharging != prev.isCharging -> true
            abs(t.batteryPct - prev.batteryPct) >= 1 -> true
            now - lastUploadAt >= heartbeatMs -> true
            else -> false
        }
        if (upload) {
            lastUploadAt = now
            if (loud) lastLoudUploadAt = now
            last = t
        }
        return upload
    }

    /** True when a "loud sound" log entry should be recorded (at most once per cooldown). */
    fun shouldLogSound(t: TelemetryData, soundThresholdDb: Int, now: Long): Boolean {
        if (t.currentDb <= soundThresholdDb) return false
        if (now - lastSoundLogAt < soundLogCooldownMs) return false
        lastSoundLogAt = now
        return true
    }

    /** True once when the battery drops below [thresholdPct] while not charging. */
    fun shouldReportLowBattery(t: TelemetryData, thresholdPct: Int): Boolean {
        if (t.isCharging || t.batteryPct >= thresholdPct) {
            lowBatteryReported = false
            return false
        }
        if (lowBatteryReported) return false
        lowBatteryReported = true
        return true
    }

    private companion object {
        /** Far enough in the past that the first event is never throttled. */
        const val NEVER = Long.MIN_VALUE / 2
    }
}
