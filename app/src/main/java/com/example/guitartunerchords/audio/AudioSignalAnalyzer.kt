package com.example.guitartunerchords.audio

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/** Measured, unmodified input properties. All levels are relative to full-scale PCM. */
data class AudioLevel(
    val rms: Double,
    val peak: Double,
    val rmsDbfs: Double,
    val peakDbfs: Double,
    val clippingPercent: Double,
    val crestFactor: Double
)

data class GateDecision(
    val accepted: Boolean,
    val gateDbfs: Double,
    val snrDb: Double,
    val reason: String? = null
)

/**
 * The sensitivity control deliberately changes the SNR margin, never the PCM samples.
 * Keeping this class Android-free makes the critical gate behaviour unit-testable.
 */
object AudioSignalAnalyzer {
    const val absoluteMinimumDbfs = -84.0
    private const val epsilon = 1e-12

    fun measure(samples: FloatArray): AudioLevel {
        if (samples.isEmpty()) return AudioLevel(0.0, 0.0, -240.0, -240.0, 0.0, 0.0)
        var sum = 0.0
        var peak = 0.0
        var clipped = 0
        for (sample in samples) {
            val value = sample.toDouble()
            if (!value.isFinite()) continue
            val absolute = kotlin.math.abs(value)
            sum += value * value
            peak = max(peak, absolute)
            if (absolute >= 0.999) clipped++
        }
        val rms = sqrt(sum / samples.size)
        val rmsDb = dbfs(rms)
        return AudioLevel(rms, peak, rmsDb, dbfs(peak), clipped * 100.0 / samples.size, if (rms > epsilon) peak / rms else 0.0)
    }

    fun gate(noiseFloorDbfs: Double, sensitivity: Int, levelDbfs: Double, wasOpen: Boolean): GateDecision {
        val margin = snrMarginDb(sensitivity)
        // A small release hysteresis prevents flicker but cannot preserve a note indefinitely.
        val gate = max(noiseFloorDbfs + margin + if (wasOpen) -2.0 else 0.0, absoluteMinimumDbfs)
        val snr = levelDbfs - noiseFloorDbfs
        return GateDecision(levelDbfs >= gate, gate, snr, if (levelDbfs < gate) "below_gate" else null)
    }

    /** 0 = resistant to noise (18 dB margin), 100 = admits quiet strings (5 dB margin). */
    fun snrMarginDb(sensitivity: Int): Double = 18.0 - 13.0 * sensitivity.coerceIn(0, 100) / 100.0

    fun dbfs(value: Double): Double = 20.0 * log10(max(value, epsilon))
}

/** Updates slowly downward only: playing a string must not become the new noise floor. */
class NoiseFloorEstimator(initialDbfs: Double = -70.0) {
    private var floorDbfs = initialDbfs.coerceIn(-120.0, -20.0)

    fun current(): Double = floorDbfs

    fun observe(levelDbfs: Double, gateOpen: Boolean): Double {
        if (!levelDbfs.isFinite() || gateOpen) return floorDbfs
        floorDbfs = when {
            levelDbfs < floorDbfs -> floorDbfs * 0.85 + levelDbfs * 0.15
            else -> floorDbfs * 0.985 + levelDbfs * 0.015
        }.coerceIn(-120.0, -20.0)
        return floorDbfs
    }
}
