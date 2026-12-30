package com.example.guitartunerchords.audio

import com.example.guitartunerchords.core.music.InstrumentTunings
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

class StringToneTest {
    @Test fun fundamentalFollowsActualOpenStringAndCalibration() {
        val cases = listOf(
            InstrumentTunings.standardFiveStringBass to 30.867706,
            InstrumentTunings.standardGuitar to 82.406889,
            InstrumentTunings.standardUkulele to 432.0
        )
        for ((instrument, hz) in cases) {
            val tone = StringTone(hz, instrument)
            tone.renderUntil(tone.samples.size)
            val level = amplitude(tone.samples, hz)
            assertTrue(level > 1_000.0)
            assertTrue(level > 3 * amplitude(tone.samples, hz * 1.059463))
            assertTrue(level > 3 * amplitude(tone.samples, hz / 1.059463))
            assertTrue(amplitude(tone.samples, 2 * hz) > level * 0.1)
            if (hz == 432.0) assertTrue(level > 5 * amplitude(tone.samples, 440.0))
        }
    }

    @Test fun stringsHaveSmoothBoundariesAndHeadroom() {
        for (instrument in InstrumentTunings.all.filterNot { it.isChromatic }) {
            val tone = StringTone(instrument.strings.first().targetFrequencyHz, instrument)
            val pcm = tone.samples
            tone.renderUntil(pcm.size)
            assertTrue(pcm.size in 67_200..86_400)
            assertEquals(0, pcm.first().toInt())
            assertEquals(0, pcm.last().toInt())
            assertTrue((0..10).all { abs(pcm[it].toInt()) < 200 })
            assertTrue((pcm.size - 100 until pcm.size).all { abs(pcm[it].toInt()) < 5 })
            assertTrue(pcm.maxOf { abs(it.toInt()) } in 4_000..27_000)
        }
    }

    @Test fun cancellationFadesFromTheFirstUnsentSampleWithoutChangingQueuedAudio() {
        val uninterrupted = StringTone(110.0, InstrumentTunings.standardGuitar)
        uninterrupted.renderUntil(uninterrupted.samples.size)
        for (sent in listOf(1, 237, 9_013, uninterrupted.samples.size - 3, uninterrupted.samples.size)) {
            val cancelled = StringTone(110.0, InstrumentTunings.standardGuitar)
            cancelled.renderUntil(minOf(sent + 37, cancelled.samples.size))
            val end = cancelled.fadeFrom(sent)
            assertArrayEquals(uninterrupted.samples.copyOf(sent), cancelled.samples.copyOf(sent))
            if (sent + 576 <= end) assertEquals(uninterrupted.samples[sent], cancelled.samples[sent])
            assertTrue(end in sent..minOf(sent + 576, cancelled.samples.size))
            assertEquals(0, cancelled.samples[end - 1].toInt())
        }
    }

    private fun amplitude(pcm: ShortArray, hz: Double): Double {
        val step = 2.0 * PI * hz / StringTone.SAMPLE_RATE
        var real = 0.0
        var imaginary = 0.0
        for (i in pcm.indices) {
            real += pcm[i] * cos(step * i)
            imaginary += pcm[i] * sin(step * i)
        }
        return 2 * hypot(real, imaginary) / pcm.size
    }
}
