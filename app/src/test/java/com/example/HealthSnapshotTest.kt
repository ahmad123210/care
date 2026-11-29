package com.example

import com.example.data.model.HealthSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthSnapshotTest {

    @Test
    fun `normal readings need no attention`() {
        val h = HealthSnapshot(heartRateBpm = 72, spo2Pct = 97.0, systolic = 125, diastolic = 80, stepsToday = 3000)
        assertTrue(h.hasAnyReading)
        assertFalse(h.needsAttention)
    }

    @Test
    fun `out of range readings need attention`() {
        assertTrue(HealthSnapshot(heartRateBpm = 130).needsAttention)
        assertTrue(HealthSnapshot(heartRateBpm = 40).needsAttention)
        assertTrue(HealthSnapshot(spo2Pct = 89.0).needsAttention)
        assertTrue(HealthSnapshot(systolic = 170, diastolic = 85).needsAttention)
    }

    @Test
    fun `missing readings are not alarms`() {
        val empty = HealthSnapshot()
        assertFalse(empty.hasAnyReading)
        assertFalse(empty.needsAttention)
    }

    @Test
    fun `round trips through the Firestore map`() {
        val h = HealthSnapshot(heartRateBpm = 80, heartRateAt = 5L, stepsToday = 1200, spo2Pct = 95.5, spo2At = 6L, systolic = 120, diastolic = 70, bloodPressureAt = 7L, updatedAt = 8L)
        assertEquals(h, HealthSnapshot.fromMap(h.toMap()))
        assertNull(HealthSnapshot.fromMap(null))
    }
}
