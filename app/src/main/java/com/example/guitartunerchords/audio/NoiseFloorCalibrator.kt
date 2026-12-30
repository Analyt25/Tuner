package com.example.guitartunerchords.audio

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Pure, robust aggregation for short microphone-noise calibration sessions. */
object NoiseFloorCalibration {
    const val MIN_DBFS = -120.0
    const val MAX_DBFS = -20.0
    private const val WARM_UP_MS = 300L
    private const val DURATION_MS = 2_500L

    /** Progress runs on the collecting dispatcher. Only the worker touches AudioRecord. */
    internal suspend fun measure(
        measurements: Flow<AudioMeasurement>,
        onProgress: (Float) -> Unit,
        nowMs: () -> Long = { System.nanoTime() / 1_000_000L }
    ): Double {
        val levels = mutableListOf<Double>()
        var startedAt: Long? = null
        // Bound the wait if a device opens successfully but supplies no samples.
        withTimeoutOrNull(2 * DURATION_MS) {
            measurements.first { measurement ->
                val now = nowMs()
                val start = startedAt ?: now.also { startedAt = it }
                val elapsed = now - start
                if (elapsed >= WARM_UP_MS) measurement.level?.let { levels += it.rmsDbfs }
                onProgress((elapsed.toFloat() / DURATION_MS).coerceIn(0f, 1f))
                elapsed >= DURATION_MS
            }
        } ?: error("Microphone calibration timed out")
        return estimateNoiseFloorDbfs(levels) ?: error("No valid noise samples were captured")
    }

    /**
     * The median rejects isolated plucks or handling noise and matches the dBFS values used by
     * [AudioSignalAnalyzer.gate]. Null means that no valid audio windows were collected.
     */
    fun estimateNoiseFloorDbfs(levelsDbfs: List<Double>): Double? {
        val sorted = levelsDbfs.filter(Double::isFinite).sorted()
        if (sorted.isEmpty()) return null
        val middle = sorted.size / 2
        val median = if (sorted.size % 2 == 0) (sorted[middle - 1] + sorted[middle]) / 2.0 else sorted[middle]
        return median.coerceIn(MIN_DBFS, MAX_DBFS)
    }
}

/** A short, pitch-free AudioRecord session used only while the tuner is stopped. */
class AndroidNoiseFloorCalibrator(private val context: Context) {
    suspend fun calibrate(
        config: AudioCaptureConfig,
        onProgress: (Float) -> Unit
    ): Double {
        val input = AndroidAudioRecorder(context, detector = null, config = { config })
        return NoiseFloorCalibration.measure(input.measurements(), onProgress)
    }
}
