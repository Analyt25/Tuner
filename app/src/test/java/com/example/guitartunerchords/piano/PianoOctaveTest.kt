package com.example.guitartunerchords.piano

import org.junit.Assert.assertEquals
import org.junit.Test

class PianoOctaveTest {
    @Test fun idleTitlesFollowTheVisibleRange() {
        for (octave in PianoKeyboard.OCTAVES) {
            assertEquals(octave..octave, PianoKeyboard(octave, false).displayedOctaves(null))
            assertEquals(octave..minOf(octave + 1, 7), PianoKeyboard(octave, true).displayedOctaves(null))
        }
    }

    @Test fun everyKeyReportsItsOwnOctaveIncludingTheUpperC() {
        val ranges = listOf(21..23, 24..35, 36..47, 48..59, 60..71, 72..83, 84..95, 96..107, 108..108)
        for (wide in listOf(false, true)) {
            val tested = mutableSetOf<Int>()
            for (base in PianoKeyboard.OCTAVES) {
                val keyboard = PianoKeyboard(base, wide)
                for (key in keyboard.keys) {
                    val actual = ranges.indexOfFirst { key.midi in it }
                    assertEquals(actual..actual, keyboard.displayedOctaves(key.midi))
                    tested += key.midi
                }
            }
            assertEquals((21..108).toSet(), tested)
        }
    }

    @Test fun movingOutOfRangeResetsTheTitle() {
        val firstOctave = PianoKeyboard(4, false)
        assertEquals(4..4, firstOctave.displayedOctaves(59))
        assertEquals(5..5, firstOctave.displayedOctaves(72))
        assertEquals(4..4, firstOctave.displayedOctaves(73))
    }
}
