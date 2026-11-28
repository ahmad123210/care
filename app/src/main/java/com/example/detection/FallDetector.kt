package com.example.detection

/**
 * Fall pattern detector on accelerometer magnitude (m/s²).
 *
 * A real fall usually looks like: a short free fall (magnitude well below 1 g),
 * a hard impact shortly after, then the body lying still. Requiring all three
 * filters out most false alarms from shaking or dropping the phone on a table
 * and picking it up again.
 */
class FallDetector(
    private val freeFallThreshold: Float = 3.5f,
    private val impactThreshold: Float = 20f,
    private val hardImpactThreshold: Float = 30f,
    private val impactWindowMs: Long = 1_000L,
    private val stillnessWindowMs: Long = 2_000L,
    private val stillnessTolerance: Float = 2.5f,
    private val stillRatioRequired: Float = 0.8f
) {
    private enum class Phase { IDLE, FREE_FALL, IMPACT }

    private var phase = Phase.IDLE
    private var freeFallAt = 0L
    private var impactAt = 0L
    private var stillSamples = 0
    private var totalSamples = 0

    /** Feeds one sample. Returns true once when a complete fall pattern is recognised. */
    fun feed(magnitude: Float, timestampMs: Long): Boolean {
        when (phase) {
            Phase.IDLE -> {
                if (magnitude < freeFallThreshold) {
                    phase = Phase.FREE_FALL
                    freeFallAt = timestampMs
                } else if (magnitude > hardImpactThreshold) {
                    startImpact(timestampMs)
                }
            }
            Phase.FREE_FALL -> {
                if (magnitude > impactThreshold) {
                    startImpact(timestampMs)
                } else if (timestampMs - freeFallAt > impactWindowMs) {
                    phase = Phase.IDLE
                }
            }
            Phase.IMPACT -> {
                // Ignore the rebound right after the impact.
                if (timestampMs - impactAt < 300L) return false
                totalSamples++
                if (kotlin.math.abs(magnitude - GRAVITY) <= stillnessTolerance) stillSamples++
                if (timestampMs - impactAt >= stillnessWindowMs + 300L) {
                    val still = totalSamples > 0 && stillSamples.toFloat() / totalSamples >= stillRatioRequired
                    phase = Phase.IDLE
                    return still
                }
            }
        }
        return false
    }

    private fun startImpact(timestampMs: Long) {
        phase = Phase.IMPACT
        impactAt = timestampMs
        stillSamples = 0
        totalSamples = 0
    }

    fun reset() {
        phase = Phase.IDLE
    }

    companion object {
        const val GRAVITY = 9.81f
    }
}
