package com.example.guitartunerchords.fretboard

import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType
import com.example.guitartunerchords.piano.PianoKeyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoScaleTest {
    @Test fun cMajorIncludesBothEndsOfTheDisplayedOctave() {
        val scale = MusicTheoryService.buildScale(PitchClass.C, ScaleType.MAJOR)
        assertEquals(setOf(60, 62, 64, 65, 67, 69, 71, 72), PianoKeyboard(4, false).scaleKeys(scale))
    }

    @Test fun aScaleStartingOnBWrapsAcrossCAndRepeatsInBothOctaves() {
        val scale = MusicTheoryService.buildScale(PitchClass.B, ScaleType.MINOR_PENTATONIC)
        assertEquals(
            setOf(62, 64, 66, 69, 71, 74, 76, 78, 81, 83),
            PianoKeyboard(4, true).scaleKeys(scale)
        )
    }

    @Test fun everyScaleIncludesEachVisibleTonicAndRespectsThePianoLimits() {
        val boards = listOf(PianoKeyboard(0, false), PianoKeyboard(4, true), PianoKeyboard(7, true))
        for (root in PitchClass.entries) {
            for (type in ScaleType.entries) {
                val scale = MusicTheoryService.buildScale(root, type)
                for (board in boards) {
                    val marked = board.scaleKeys(scale)
                    assertTrue(marked.all { it in board.first..board.last && it in 21..108 })
                    for (midi in board.first..board.last) {
                        val degree = Math.floorMod(midi - root.semitonesFromC, 12)
                        assertEquals(degree in type.intervals, midi in marked)
                    }
                }
            }
        }
    }
}
