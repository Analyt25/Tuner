package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioMeasurement
import com.example.guitartunerchords.audio.AudioSignalAnalyzer
import com.example.guitartunerchords.audio.NoiseFloorCalibration
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseFloorCalibrationTest {
    @Test fun onlyRawLevelsAfterWarmUpContributeToTheCalibration() = runBlocking {
        val frames = listOf(0.1f, 0.2f, 0.001f, 0.002f, 0.0005f).map { sample ->
            val level = AudioSignalAnalyzer.measure(floatArrayOf(sample))
            AudioMeasurement(level.rms, level.peak, pitch = null, level = level)
        }.asFlow()
        val times = listOf(100L, 300L, 400L, 2_599L, 2_600L).iterator()
        val progress = mutableListOf<Float>()
        val result = NoiseFloorCalibration.measure(frames, { progress += it }, times::next)
        assertEquals(-60.0, result, 0.001)
        assertEquals(0f, progress.first(), 0f)
        assertEquals(1f, progress.last(), 0f)
    }

    @Test fun emptyInputHasNoCalibrationResult() {
        assertNull(NoiseFloorCalibration.estimateNoiseFloorDbfs(emptyList()))
        assertNull(NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(Double.NaN, Double.POSITIVE_INFINITY)))
    }

    @Test fun silenceIsLimitedToTheSupportedFloor() {
        assertEquals(-120.0, NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(-240.0, -200.0, -180.0))!!, 0.0001)
    }

    @Test fun stableWeakNoiseUsesItsMedian() {
        assertEquals(-68.0, NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(-69.0, -68.0, -68.0, -67.0, -66.0))!!, 0.0001)
    }

    @Test fun isolatedLoudPeaksDoNotDistortTheResult() {
        val result = NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(-72.0, -71.0, -71.0, -70.0, -69.0, -8.0, -4.0))
        assertEquals(-70.0, result!!, 0.0001)
    }

    @Test fun resultIsAlwaysWithinSupportedBounds() {
        assertEquals(-20.0, NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(0.0, 4.0))!!, 0.0001)
        val result = NoiseFloorCalibration.estimateNoiseFloorDbfs(listOf(-120.0, -90.0, -40.0, -20.0))!!
        assertTrue(result in NoiseFloorCalibration.MIN_DBFS..NoiseFloorCalibration.MAX_DBFS)
    }
}
