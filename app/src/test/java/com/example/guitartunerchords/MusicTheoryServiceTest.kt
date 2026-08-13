package com.example.guitartunerchords

import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.ChordType
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.Interval
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.MusicalChord
import com.example.guitartunerchords.core.music.MusicalNote
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType
import com.example.guitartunerchords.core.music.nearestString
import com.example.guitartunerchords.core.music.stringsWithCapo
import com.example.guitartunerchords.core.music.toGuitarStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicTheoryServiceTest {
    @Test fun midiAndFrequencyConversionsUseTheConfiguredA4Reference() {
        val a4 = MusicalNote(PitchClass.A, 4)

        assertEquals(69, MusicTheoryService.midiFor(a4))
        assertEquals(a4, MusicTheoryService.noteFromMidi(69))
        assertEquals(440.0, MusicTheoryService.frequencyForMidi(69), 0.0001)
        assertEquals(432.0, MusicTheoryService.frequencyFor(a4, 432.0), 0.0001)
    }

    @Test fun frequencyMapsToNearestNoteAndReportsCentsDeviation() {
        val exact = MusicTheoryService.nearestNoteForFrequency(440.0)
        val octaveAbove = MusicTheoryService.nearestNoteForFrequency(880.0)

        assertEquals(MusicalNote(PitchClass.A, 4), exact.note)
        assertEquals(0.0, exact.centsDeviation, 0.0001)
        assertEquals(MusicalNote(PitchClass.A, 5), octaveAbove.note)
        assertEquals(1200.0, MusicTheoryService.centsDeviation(880.0, 440.0), 0.0001)
    }

    @Test fun pitchClassesHaveSharpAndFlatDisplays() {
        assertEquals("C♯", PitchClass.C_SHARP.display(AccidentalPreference.SHARPS))
        assertEquals("D♭", PitchClass.C_SHARP.display(AccidentalPreference.FLATS))
        assertEquals("B♭3", MusicalNote(PitchClass.A_SHARP, 3).display(AccidentalPreference.FLATS))
    }

    @Test fun transpositionPreservesOctavesAndChordQuality() {
        assertEquals(MusicalNote(PitchClass.B, 3), MusicTheoryService.transpose(MusicalNote(PitchClass.C, 4), -1))
        assertEquals(PitchClass.D_SHARP, MusicTheoryService.transpose(PitchClass.C, 3))

        val transposed = MusicTheoryService.transpose(MusicalChord(PitchClass.C, ChordType.MINOR), 2)
        assertEquals(MusicalChord(PitchClass.D, ChordType.MINOR), transposed)
    }

    @Test fun intervalsScalesAndChordsAreBuiltFromMusicalData() {
        assertEquals(Interval.MAJOR_THIRD, MusicTheoryService.intervalBetween(MusicalNote(PitchClass.C, 4), MusicalNote(PitchClass.E, 4)))
        assertEquals(Interval.PERFECT_FIFTH, MusicTheoryService.intervalBetween(PitchClass.D, PitchClass.A))
        assertEquals(
            listOf(PitchClass.C, PitchClass.D, PitchClass.E, PitchClass.F, PitchClass.G, PitchClass.A, PitchClass.B),
            MusicTheoryService.buildScale(PitchClass.C, ScaleType.MAJOR)
        )
        assertEquals(
            listOf(PitchClass.A, PitchClass.C, PitchClass.E, PitchClass.G),
            MusicTheoryService.buildChord(PitchClass.A, ChordType.MINOR_SEVENTH)
        )
        assertEquals("♭3", MusicTheoryService.degreeLabel(PitchClass.C, PitchClass.D_SHARP))
    }

    @Test fun fretboardContainsExpectedOpenAndFrettedNotes() {
        val notes = MusicTheoryService.buildFretboardNotes(InstrumentTunings.standardGuitar, fretCount = 2)

        assertEquals(18, notes.size)
        assertEquals(MusicalNote(PitchClass.E, 2), notes.first { it.stringNumber == 6 && it.fret == 0 }.note)
        assertEquals(MusicalNote(PitchClass.F_SHARP, 2), notes.first { it.stringNumber == 6 && it.fret == 2 }.note)
        assertEquals(92.4986, notes.first { it.stringNumber == 6 && it.fret == 2 }.frequencyHz, 0.001)
    }

    @Test fun capoChangesSoundingNotesWithoutChangingOriginalTuning() {
        val original = InstrumentTunings.standardGuitar
        val capo = MusicTheoryService.applyCapo(original, capoFret = 2)

        assertEquals(MusicalNote(PitchClass.E, 2), original.strings.first().note)
        assertEquals(MusicalNote(PitchClass.F_SHARP, 2), capo.strings.first().note)
        assertEquals(92.4986, capo.strings.first().targetFrequencyHz, 0.001)
        assertEquals(MusicalChord(PitchClass.D, ChordType.MAJOR), MusicTheoryService.chordFormForCapo(MusicalChord(PitchClass.E, ChordType.MAJOR), 2))
        assertEquals(MusicalChord(PitchClass.E, ChordType.MAJOR), MusicTheoryService.soundingChordForCapo(MusicalChord(PitchClass.D, ChordType.MAJOR), 2))
    }

    @Test fun builtInTuningsCoverRequiredInstrumentStringCounts() {
        assertEquals(6, InstrumentTunings.standardGuitar.strings.size)
        assertEquals(7, InstrumentTunings.standardSevenStringGuitar.strings.size)
        assertEquals(8, InstrumentTunings.standardEightStringGuitar.strings.size)
        assertEquals(4, InstrumentTunings.standardBass.strings.size)
        assertEquals(5, InstrumentTunings.standardFiveStringBass.strings.size)
        assertEquals(4, InstrumentTunings.standardUkulele.strings.size)
        assertTrue(InstrumentTunings.voice.isChromatic)
        assertTrue(InstrumentTunings.voice.strings.isEmpty())
        assertTrue(InstrumentTunings.all.all { it.strings.map { string -> string.number }.distinct().size == it.strings.size })
        assertFalse(InstrumentTunings.all.any { it.isUserCreated })
    }

    @Test fun ukuleleUsesPhysicalReentrantOrderRatherThanPitchOrder() {
        val ukulele = InstrumentTunings.standardUkulele
        val strings = ukulele.stringsInPhysicalOrder()

        assertEquals(listOf("G4", "C4", "E4", "A4"), strings.map { it.note.display() })
        assertEquals(listOf(4, 3, 2, 1), strings.map { it.number })
        assertEquals(listOf(67, 60, 64, 69), strings.map { MusicTheoryService.midiFor(it.note) })
        assertEquals(392.0, strings[0].targetFrequencyHz, 0.01)
        assertEquals(261.63, strings[1].targetFrequencyHz, 0.01)
        assertEquals(329.63, strings[2].targetFrequencyHz, 0.01)
        assertEquals(440.0, strings[3].targetFrequencyHz, 0.01)

        val targets = ukulele.toGuitarStrings()
        assertEquals(listOf(4, 3, 2, 1), targets.map { it.number })
        assertEquals(4, nearestString(392.0, targets, 440.0)?.number)
        assertEquals(3, nearestString(261.63, targets, 440.0)?.number)
        assertEquals(2, nearestString(329.63, targets, 440.0)?.number)
        assertEquals(1, nearestString(440.0, targets, 440.0)?.number)
    }

    @Test fun tunerStringAdaptersApplyCapoWithoutChangingTheBaseTuning() {
        val base = InstrumentTunings.standardSevenStringGuitar.toGuitarStrings()
        val capo = stringsWithCapo(base, 2)

        assertEquals(35, base.first().midi)
        assertEquals(37, capo.first().midi)
        assertEquals("C♯2", MusicTheoryService.noteFromMidi(capo.first().midi).display())
    }
}
