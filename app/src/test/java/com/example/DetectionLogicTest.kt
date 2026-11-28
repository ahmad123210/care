package com.example

import com.example.data.model.CareDevice
import com.example.data.model.MedicineSchedule
import com.example.detection.FallDetector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionLogicTest {

    /** Feeds [values] at 20 ms intervals starting at [start]; returns true if a fall was reported. */
    private fun FallDetector.run(values: List<Float>, start: Long = 0L): Boolean {
        var t = start
        var fired = false
        for (v in values) {
            if (feed(v, t)) fired = true
            t += 20L
        }
        return fired
    }

    private fun repeat(v: Float, ms: Int) = List(ms / 20) { v }

    @Test
    fun freeFallImpactAndStillnessIsAFall() {
        val samples = repeat(9.8f, 400) + repeat(1.5f, 300) + listOf(28f, 18f, 14f) + repeat(9.8f, 2600)
        assertTrue(FallDetector().run(samples))
    }

    @Test
    fun impactFollowedByMovementIsNotAFall() {
        // Phone dropped, then picked up and carried around.
        val moving = List(130) { if (it % 2 == 0) 14f else 5f }
        val samples = repeat(9.8f, 400) + repeat(1.5f, 300) + listOf(28f) + moving
        assertFalse(FallDetector().run(samples))
    }

    @Test
    fun freeFallWithoutImpactIsNotAFall() {
        val samples = repeat(9.8f, 400) + repeat(1.5f, 300) + repeat(9.8f, 3000)
        assertFalse(FallDetector().run(samples))
    }

    @Test
    fun normalWalkingIsNotAFall() {
        val walking = List(500) { if (it % 10 < 5) 12f else 8f }
        assertFalse(FallDetector().run(walking))
    }

    @Test
    fun quietHoursWrapPastMidnight() {
        val d = CareDevice(quietHoursStart = 22, quietHoursEnd = 7)
        assertTrue(d.isQuietHour(23))
        assertTrue(d.isQuietHour(3))
        assertFalse(d.isQuietHour(7))
        assertFalse(d.isQuietHour(12))
        assertFalse(CareDevice().isQuietHour(23))
        assertTrue(CareDevice(quietHoursStart = 13, quietHoursEnd = 15).isQuietHour(14))
    }

    @Test
    fun takenTodayResetsTheNextDay() {
        val now = System.currentTimeMillis()
        assertTrue(MedicineSchedule.isSameDay(now, now))
        assertFalse(MedicineSchedule.isSameDay(now - 2L * 24 * 3600 * 1000, now))
        assertFalse(MedicineSchedule.isSameDay(0L, now))
    }

    @Test
    fun deviceGoesStaleAfterTwoMinutes() {
        val now = 10_000_000L
        assertFalse(CareDevice(lastHeartbeat = now - 60_000L).isStale(now))
        assertTrue(CareDevice(lastHeartbeat = now - 3 * 60_000L).isStale(now))
    }
}
