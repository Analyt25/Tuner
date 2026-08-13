package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioSignalAnalyzer
import com.example.guitartunerchords.audio.NoiseFloorEstimator
import com.example.guitartunerchords.audio.YinPitchDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioSignalAnalyzerTest {
    @Test fun `same quiet string is rejected at low sensitivity and accepted at high sensitivity`() {
        // -62 dBFS is clearly above a calibrated -70 dBFS room floor, but not by 18 dB.
        val low = AudioSignalAnalyzer.gate(noiseFloorDbfs = -70.0, sensitivity = 0, levelDbfs = -62.0, wasOpen = false)
        val high = AudioSignalAnalyzer.gate(noiseFloorDbfs = -70.0, sensitivity = 100, levelDbfs = -62.0, wasOpen = false)
        assertFalse(low.accepted)
        assertTrue(high.accepted)
        assertTrue(high.gateDbfs < low.gateDbfs)
    }

    @Test fun `gate never accepts noise beneath absolute floor`() {
        val decision = AudioSignalAnalyzer.gate(noiseFloorDbfs = -110.0, sensitivity = 100, levelDbfs = -90.0, wasOpen = false)
        assertFalse(decision.accepted)
        assertEquals(AudioSignalAnalyzer.absoluteMinimumDbfs, decision.gateDbfs, 0.0001)
    }

    @Test fun `noise estimator does not learn a plucked string as ambient noise`() {
        val estimator = NoiseFloorEstimator(-70.0)
        repeat(30) { estimator.observe(-69.0, gateOpen = false) }
        val before = estimator.current()
        repeat(30) { estimator.observe(-30.0, gateOpen = true) }
        assertEquals(before, estimator.current(), 0.0001)
    }

    @Test fun `yin detects all standard guitar strings including E2`() {
        val detector = YinPitchDetector()
        val sampleRate = 48_000
        listOf(82.41, 110.0, 146.83, 196.0, 246.94, 329.63).forEach { frequency ->
            val result = detector.detect(sine(frequency, sampleRate), sampleRate)
            assertNotNull("No pitch for $frequency Hz", result)
            assertEquals(frequency, result!!.frequency, 1.2)
        }
    }

    private fun sine(frequency: Double, sampleRate: Int): FloatArray = FloatArray(6_144) { index ->
        (0.12 * sin(2.0 * PI * frequency * index / sampleRate)).toFloat()
    }
}
