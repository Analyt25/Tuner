package com.example.guitartunerchords.piano

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoPlayModeTest {
    @Test fun normalPlayingKeepsTheExactSetOfHeldKeys() {
        assertEquals(setOf(60, 64, 67), PianoPlayMode.SINGLE.soundingNotes(listOf(60, 64, 67, 60)))
        for (mode in PianoPlayMode.entries) assertTrue(mode.soundingNotes(emptySet()).isEmpty())
    }

    @Test fun everyRootKeepsThreeDistinctPitchesWithinTheKeyboard() {
        for (root in 21..108) {
            for ((mode, third) in listOf(PianoPlayMode.MAJOR to 4, PianoPlayMode.MINOR to 3)) {
                val chord = mode.soundingNotes(listOf(root))
                assertEquals(3, chord.size)
                assertTrue(root in chord)
                assertTrue(chord.all { it in 21..108 })
                assertEquals(setOf(0, third, 7), chord.map { Math.floorMod(it - root, 12) }.toSet())
            }
        }
        assertEquals(setOf(100, 103, 108), PianoPlayMode.MAJOR.soundingNotes(listOf(108)))
        assertEquals(setOf(99, 103, 108), PianoPlayMode.MINOR.soundingNotes(listOf(108)))
    }

    @Test fun overlappingTriadsShareOneVoiceUntilBothRootsLeave() {
        val major = PianoPlayMode.MAJOR
        assertEquals(setOf(60, 64, 67, 71, 74), major.soundingNotes(listOf(60, 67)))
        assertEquals(setOf(60, 64, 67), major.soundingNotes(listOf(60)))
        assertEquals(setOf(67, 71, 74), major.soundingNotes(listOf(67)))
    }
}
