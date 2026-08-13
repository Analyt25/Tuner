package com.example.guitartunerchords.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioRecord
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/** Pure, robust aggregation for short microphone-noise calibration sessions. */
object NoiseFloorCalibration {
    const val MIN_DBFS = -120.0
    const val MAX_DBFS = -20.0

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
    ): Double = withContext(Dispatchers.IO) {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("RECORD_AUDIO permission is not granted")
        }
        val input = AudioInputFactory(context).create(config.profile)
            ?: throw IllegalStateException("Microphone is unavailable or busy")
        val recorder = input.record
        val floatBuffer = FloatArray(READ_SIZE)
        val shortBuffer = ShortArray(READ_SIZE)
        val levels = mutableListOf<Double>()
        try {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) error("AudioRecord did not start")
            val startedAt = android.os.SystemClock.elapsedRealtime()
            while (true) {
                currentCoroutineContext().ensureActive()
                val count = if (input.diagnostics.encoding == PcmEncoding.FLOAT) {
                    recorder.read(floatBuffer, 0, floatBuffer.size, AudioRecord.READ_BLOCKING)
                } else {
                    recorder.read(shortBuffer, 0, shortBuffer.size, AudioRecord.READ_BLOCKING)
                }
                if (count < 0) error("AudioRecord read failed: $count")
                if (count == 0) continue
                val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
                if (elapsed >= WARM_UP_MS) {
                    val samples = FloatArray(count) { index ->
                        if (input.diagnostics.encoding == PcmEncoding.FLOAT) floatBuffer[index].coerceIn(-1f, 1f)
                        else shortBuffer[index] / 32768f
                    }
                    levels += AudioSignalAnalyzer.measure(samples).rmsDbfs
                }
                onProgress((elapsed.toFloat() / DURATION_MS).coerceIn(0f, 1f))
                if (elapsed >= DURATION_MS) break
            }
            NoiseFloorCalibration.estimateNoiseFloorDbfs(levels)
                ?: error("No valid noise samples were captured")
        } finally {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            } catch (_: IllegalStateException) {
                // A failed or cancelled recording still must be released below.
            } finally {
                recorder.release()
            }
        }
    }

    private companion object {
        const val READ_SIZE = 1_024
        const val WARM_UP_MS = 300L
        const val DURATION_MS = 2_500L
    }
}
