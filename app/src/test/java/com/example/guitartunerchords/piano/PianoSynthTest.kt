package com.example.guitartunerchords.piano

import com.example.guitartunerchords.piano.PianoSynth.Companion.SAMPLE_RATE
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.channels.FileChannel
import kotlin.math.*

class PianoSynthTest {
    private val synth = PianoSynth(bank)

    @Test fun noKeyIsTransposedByMoreThanASemitone() {
        for (midi in 21..108) {
            assertTrue(abs(bank.root(midi) - midi) <= 1)
            synth.setKeys(setOf(midi), 440.0)
            val samples = render(90)
            assertTrue("Silent key $midi", peak(samples) > 400)
            assertTrue("Expected stereo recording", samples.indices.step(2).any { samples[it] != samples[it + 1] })
            synth.stopAll()
        }
    }

    @Test fun renderedPitchesIncludeBothEndsOfThePianoAndRespectConcertPitch() {
        for ((midi, reference, hz) in listOf(
            // The strongest low partial in the A0 recording is its third harmonic.
            Triple(21, 440.0, 27.5 * 3),
            Triple(60, 440.0, 261.6256),
            Triple(61, 440.0, 277.1826),
            Triple(69, 432.0, 432.0),
            Triple(81, 432.0, 864.0),
            Triple(108, 440.0, 4186.009)
        )) {
            synth.noteOn(midi, reference)
            val samples = render(if (midi == 108) 250 else 1_000)
            val component = amplitude(samples, hz)
            assertTrue("Missing pitch for MIDI $midi", component > if (midi == 108) 120 else 500)
            assertTrue(component > 5 * amplitude(samples, hz * 1.05946))
            assertTrue(component > 5 * amplitude(samples, hz / 1.05946))
            if (reference == 432.0) assertTrue(component > 5 * amplitude(samples, hz * 440.0 / reference))
            synth.stopAll()
        }
    }

    @Test fun releasingOneKeyLeavesTheOtherKeysAudible() {
        synth.setKeys(setOf(60, 64, 67), 440.0)
        val chord = render(250)
        for (hz in listOf(261.63, 329.63, 392.0)) assertTrue(amplitude(chord, hz) > 2_000)
        synth.setKeys(setOf(60, 67), 440.0)
        render(250)
        val remaining = render(250)
        assertTrue(amplitude(remaining, 261.63) > 400)
        assertTrue(amplitude(remaining, 392.0) > 900)
        assertTrue(amplitude(remaining, 329.63) < 30)
    }

    @Test fun heldNotesKeepTheirCursorWhenMoreFingersLandOrSlide() {
        val reference = PianoSynth(bank)
        val c = setOf(60)
        reference.setKeys(c, 440.0)
        synth.setKeys(c, 440.0)
        repeat(5) {
            val part = render(120)
            val expected = ShortArray(part.size)
            reference.render(expected)
            assertArrayEquals(expected, part)
            synth.setKeys(c, 440.0)
        }
    }

    @Test fun heldBassIsSampleAccurateThroughFastRunsAndPedalVoiceStealing() {
        val bass = setOf(36, 43)
        val reference = PianoSynth(bank)
        reference.setKeys(bass, 440.0)
        synth.setKeys(bass, 440.0)

        fun advanceBoth(ms: Int) {
            val scratch = render(ms)
            reference.render(scratch)
        }

        fun compareBassAfterRelease() {
            // Let the dampers settle before comparing both stereo channels.
            advanceBoth(700)
            val actual = render(100)
            val expected = ShortArray(actual.size).also(reference::render)
            assertTrue("The reference bass must still sound", peak(expected) > 0)
            assertArrayEquals(expected, actual)
        }

        for (pedal in listOf(false, true)) {
            synth.sustain(pedal)
            reference.sustain(pedal)
            // With the pedal down the distinct strikes exceed all 32 slots before
            // any recording ends. The two oldest voices still belong to held keys.
            for (note in 60..95) {
                synth.setKeys(bass + note, 440.0)
                val chord = render(20)
                val bassOnly = ShortArray(chord.size).also(reference::render)
                assertFalse("Right hand silent at note $note", chord.contentEquals(bassOnly))
                synth.setKeys(bass, 440.0)
                advanceBoth(5)
            }
            synth.sustain(false)
            reference.sustain(false)
            compareBassAfterRelease()
        }

        synth.setKeys(setOf(43), 440.0)
        reference.setKeys(setOf(43), 440.0)
        compareBassAfterRelease()
        synth.setKeys(emptySet(), 440.0)
        render(700)
        assertFalse(synth.isPlaying)
    }

    @Test fun pedalSustainsReleasedNotesAcrossOctavesUntilLifted() {
        synth.sustain(true)
        synth.setKeys(setOf(60), 440.0)
        render(90)
        synth.setKeys(emptySet(), 440.0)
        render(100)
        synth.setKeys(setOf(76), 440.0)
        val overlap = render(200)
        assertTrue(amplitude(overlap, 261.63) > 500)
        assertTrue(amplitude(overlap, 659.26) > 500)
        synth.sustain(false)
        render(430)
        val tail = render(200)
        assertTrue(amplitude(tail, 261.63) < 20)
        assertTrue(amplitude(tail, 659.26) > 70)
        synth.setKeys(emptySet(), 440.0)
        render(600)
        assertFalse(synth.isPlaying)
    }

    @Test fun shortTapRetainsAnAudibleAttackThenFadesToSilence() {
        synth.noteOn(69, 440.0)
        synth.noteOff(69)
        val attack = render(100)
        assertEquals(0, attack.first().toInt())
        assertTrue(peak(attack) > 1_000)
        val ring = render(40)
        assertTrue(peak(ring) > 500)
        render(160)
        assertTrue(peak(render(40)) < peak(ring) / 4)
        render(360)
        assertFalse(synth.isPlaying)
        assertEquals(0, peak(render(10)))
    }

    @Test fun heldKeyDecaysNaturallyWithoutPedalAndCanBeStruckAgain() {
        synth.noteOn(69, 440.0)
        val attack = render(100)
        render(1_000)
        val tail = render(100)
        assertTrue(peak(tail) in 1..(peak(attack) / 2))
        repeat(100) { render(100) }
        assertFalse(synth.isPlaying)
        synth.setKeys(setOf(69, 72), 440.0)
        val secondHand = PianoSynth(bank)
        secondHand.noteOn(72, 440.0)
        // Adding a note must not restart a key that has already faded to silence.
        assertArrayEquals(ShortArray(SAMPLE_RATE / 5).also(secondHand::render), render(100))
        synth.noteOff(72)
        render(600)
        synth.noteOff(69)
        synth.noteOn(69, 440.0)
        assertArrayEquals(attack, render(100))
    }

    @Test fun onlyPedalLoopsRecordingsAndPedalUpDampsReleasedKeysAtBothOutputRates() {
        for (rate in listOf(44_100, SAMPLE_RATE)) {
            val instrument = PianoSynth(bank, rate)
            val block = ShortArray(2 * rate / 10)
            for (root in 21..108 step 3) {
                val loop = PianoSustain.forRoot(root)
                assertTrue(loop.start > 0 && loop.start + PianoSustain.FADE < loop.end)
                assertTrue(loop.end < bank.frames(root).limit() - 1)
                instrument.noteOn(root, 440.0)
                repeat(120) { instrument.render(block) }
                assertFalse("Looped without pedal: MIDI $root at $rate Hz", instrument.isPlaying)
                assertEquals(0, peak(block))
                instrument.noteOff(root)

                instrument.sustain(true)
                instrument.noteOn(root, 440.0)
                instrument.render(block)
                instrument.noteOff(root)
                repeat(120) { instrument.render(block) }
                assertTrue("Lost MIDI $root at $rate Hz", peak(block) > 10)
                instrument.sustain(false)
                repeat(7) { instrument.render(block) }
                assertFalse(instrument.isPlaying)
            }
        }
    }

    @Test fun latePedalPicksUpCurrentLevelAndLiftingItRestoresNaturalDecayOnHeldKey() {
        val reference = PianoSynth(bank)
        for (piano in listOf(synth, reference)) {
            piano.noteOn(60, 440.0)
            piano.render(ShortArray(2 * SAMPLE_RATE))
        }
        synth.sustain(true)
        val afterPress = render(100)
        assertArrayEquals(ShortArray(afterPress.size).also(reference::render), afterPress)
        repeat(100) {
            val level = peak(render(100))
            assertTrue("Pedal changed level to $level", level in 1..(peak(afterPress) * 2))
        }
        synth.sustain(false)
        render(700)
        assertTrue(peak(render(100)) > 0)
        repeat(100) { render(100) }
        assertFalse(synth.isPlaying)
    }

    @Test fun stopClearsEvenDenseGlissandosAndInvalidKeysStaySilent() {
        synth.sustain(true)
        for (midi in 21..108) synth.noteOn(midi, 440.0)
        assertTrue(peak(render(50)) in 1 until Short.MAX_VALUE.toInt())
        synth.stopAll()
        synth.noteOn(20, 440.0)
        synth.noteOn(109, 440.0)
        synth.noteOn(69, Double.NaN)
        synth.noteOn(69, 0.0)
        assertFalse(synth.isPlaying)
        assertEquals(0, peak(render(10)))
        synth.setKeys(setOf(60), 440.0)
        synth.setKeys(emptySet(), 440.0)
        render(650)
        assertFalse(synth.isPlaying)
    }

    private fun render(milliseconds: Int) = ShortArray(2 * SAMPLE_RATE * milliseconds / 1000).also(synth::render)
    private fun peak(samples: ShortArray) = samples.maxOf { abs(it.toInt()) }

    // Test the mono sum as well, since a phone may have only one speaker.
    private fun amplitude(samples: ShortArray, hz: Double): Double {
        val count = samples.size / 2
        val step = 2.0 * PI * hz / SAMPLE_RATE
        var real = 0.0
        var imaginary = 0.0
        for (i in 0 until count) {
            val value = (samples[2 * i] + samples[2 * i + 1]) * .5 * (1 - cos(2 * PI * i / count))
            real += value * cos(step * i)
            imaginary += value * sin(step * i)
        }
        return 2.0 * hypot(real, imaginary) / count
    }

    companion object {
        private val bank = PianoSamples { path ->
            File("src/main/assets", path).inputStream().use {
                it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.channel.size())
            }
        }
    }
}
