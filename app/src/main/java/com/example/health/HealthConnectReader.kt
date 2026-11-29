package com.example.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.data.model.HealthSnapshot
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Reads a few vital signs from Health Connect on the target phone (read only).
 * Nothing is read unless the person granted the permissions in Health Connect.
 */
class HealthConnectReader(private val context: Context) {

    enum class Availability { AVAILABLE, NEEDS_INSTALL_OR_UPDATE, NOT_SUPPORTED }

    fun availability(): Availability = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> Availability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Availability.NEEDS_INSTALL_OR_UPDATE
        else -> Availability.NOT_SUPPORTED
    }

    private val client: HealthConnectClient? by lazy {
        if (availability() == Availability.AVAILABLE) HealthConnectClient.getOrCreate(context) else null
    }

    suspend fun hasPermissions(): Boolean {
        val c = client ?: return false
        return c.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
    }

    /** Reads the latest values. Returns null when Health Connect or its permissions are missing. */
    suspend fun readSnapshot(now: Instant = Instant.now()): HealthSnapshot? {
        val c = client ?: return null
        val granted = c.permissionController.getGrantedPermissions()
        if (granted.isEmpty()) return null

        val lastDay = TimeRangeFilter.between(now.minus(24, ChronoUnit.HOURS), now)

        var hr = 0 to 0L
        if (HealthPermission.getReadPermission(HeartRateRecord::class) in granted) {
            val recent = TimeRangeFilter.between(now.minus(3, ChronoUnit.HOURS), now)
            val sample = c.readRecords(ReadRecordsRequest(HeartRateRecord::class, recent, ascendingOrder = false, pageSize = 5))
                .records.flatMap { it.samples }.maxByOrNull { it.time }
            if (sample != null) hr = sample.beatsPerMinute.toInt() to sample.time.toEpochMilli()
        }

        var steps = 0L
        if (HealthPermission.getReadPermission(StepsRecord::class) in granted) {
            val dayStart = now.atZone(ZoneId.systemDefault()).toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()
            val result = c.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(dayStart, now)))
            steps = result[StepsRecord.COUNT_TOTAL] ?: 0L
        }

        var spo2 = 0.0 to 0L
        if (HealthPermission.getReadPermission(OxygenSaturationRecord::class) in granted) {
            val rec = c.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, lastDay, ascendingOrder = false, pageSize = 1))
                .records.firstOrNull()
            if (rec != null) spo2 = rec.percentage.value to rec.time.toEpochMilli()
        }

        var bp = Triple(0, 0, 0L)
        if (HealthPermission.getReadPermission(BloodPressureRecord::class) in granted) {
            val rec = c.readRecords(ReadRecordsRequest(BloodPressureRecord::class, lastDay, ascendingOrder = false, pageSize = 1))
                .records.firstOrNull()
            if (rec != null) {
                bp = Triple(rec.systolic.inMillimetersOfMercury.toInt(), rec.diastolic.inMillimetersOfMercury.toInt(), rec.time.toEpochMilli())
            }
        }

        return HealthSnapshot(
            heartRateBpm = hr.first, heartRateAt = hr.second,
            stepsToday = steps,
            spo2Pct = spo2.first, spo2At = spo2.second,
            systolic = bp.first, diastolic = bp.second, bloodPressureAt = bp.third,
            updatedAt = now.toEpochMilli()
        )
    }

    companion object {
        private const val PROVIDER = "com.google.android.apps.healthdata"

        val PERMISSIONS: Set<String> = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(OxygenSaturationRecord::class),
            HealthPermission.getReadPermission(BloodPressureRecord::class)
        )

        fun permissionContract() = PermissionController.createRequestPermissionResultContract()

        /** Opens the Play Store so the person can install or update Health Connect. */
        fun installIntent(): Intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding")
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", "com.ahmadcare")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
