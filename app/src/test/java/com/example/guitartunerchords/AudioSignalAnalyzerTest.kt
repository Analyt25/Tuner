package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioDspWindow
import com.example.guitartunerchords.audio.AudioSignalAnalyzer
import com.example.guitartunerchords.audio.NoiseFloorEstimator
import com.example.guitartunerchords.audio.YinPitchDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.log2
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

    @Test fun `capture processing stays within one cent from five string bass through treble`() {
        val detector = YinPitchDetector()
        for (rate in listOf(44_100, 48_000)) {
            for (frequency in listOf(30.8677, 41.2034, 46.2493, 61.7354, 82.4069, 110.0, 329.63, 440.0, 1495.0)) {
                assertPitch(detector, sine(frequency, rate), rate, frequency, 1.0)
            }
        }
    }

    @Test fun `low B keeps its fundamental through offset decay louder second harmonic and noise`() {
        val detector = YinPitchDetector()
        val frequency = 30.8677
        val random = Random(31)
        for (rate in listOf(44_100, 48_000)) {
            val raw = FloatArray(6_144) { i ->
                val phase = 2.0 * PI * frequency * i / rate
                val signal = 0.2 * sin(phase) + 0.35 * sin(2 * phase) + 0.06 * sin(3 * phase)
                (0.12 + signal * (1 - 0.4 * i / 6_144) + random.nextGaussian() * 0.008).toFloat()
            }
            assertPitch(detector, raw, rate, frequency, 2.0)
        }
    }

    @Test fun `yin does not report an out of range low tone as the lower frequency limit`() {
        val detector = YinPitchDetector()
        for (rate in listOf(44_100, 48_000)) assertNull(detector.detect(sine(26.0, rate), rate))
    }

    private fun assertPitch(detector: YinPitchDetector, raw: FloatArray, rate: Int, expected: Double, tolerance: Double) {
        val dsp = FloatArray(raw.size)
        val input = FloatArray(raw.size)
        AudioDspWindow.copyRemoveDc(raw, dsp)
        AudioDspWindow.normaliseForDetector(dsp, input)
        val pitch = detector.detect(input, rate)
        val label = "$expected Hz at $rate Hz"
        assertNotNull(label, pitch)
        assertEquals(label, 0.0, 1200 * log2(pitch!!.frequency / expected), tolerance)
    }

    private fun sine(frequency: Double, sampleRate: Int): FloatArray = FloatArray(6_144) { index ->
        (0.12 * sin(2.0 * PI * frequency * index / sampleRate)).toFloat()
    }
}
