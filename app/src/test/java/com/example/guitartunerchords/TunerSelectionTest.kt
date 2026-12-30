package com.example.guitartunerchords

import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.NoteCalculator
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.core.music.toGuitarStrings
import com.example.guitartunerchords.data.parseCustomNote
import com.example.guitartunerchords.fretboard.fretboardTuning
import com.example.guitartunerchords.tuner.TunerStatus
import com.example.guitartunerchords.tuner.TunerUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

class TunerSelectionTest {
    @Test fun headstockChoiceFollowsStringCountForGuitarsAndUserTunings() {
        val state = TunerUiState()
        for (profile in InstrumentTunings.all) {
            val expected = profile.strings.size in 6..8
            val builtIn = state.withInstrument(profile)
            assertEquals(expected, builtIn.canChooseHeadstock)
            assertEquals(false, builtIn.withPreset(TuningPreset.CHROMATIC).canChooseHeadstock)
            if (expected) {
                val custom = profile.copy(id = "user-guitar", isUserCreated = true)
                assertTrue(state.withInstrument(custom).canChooseHeadstock)
            }
        }
        assertTrue(state.withPreset(TuningPreset.DROP_D).canChooseHeadstock)
    }

    @Test fun customNotesStayWithinTheTunerRangeAndAccidentalsCrossOctaves() {
        assertEquals(21, MusicTheoryService.midiFor(parseCustomNote("A0")))
        assertEquals(90, MusicTheoryService.midiFor(parseCustomNote("F#6")))
        assertEquals(parseCustomNote("B2"), parseCustomNote("C♭3"))
        assertEquals(parseCustomNote("C4"), parseCustomNote("B#3"))
        for (invalid in listOf("G#0", "G6", "C45", "H3", "A")) {
            assertThrows(IllegalArgumentException::class.java) { parseCustomNote(invalid) }
        }
    }

    @Test fun changingProfileClearsThePreviousNoteAndUsesTheInstrumentsOwnStandardTuning() {
        val previous = TunerUiState(
            microphoneActive = true, status = TunerStatus.IN_TUNE, frequency = 110.0,
            note = NoteCalculator.fromFrequency(110.0), cents = 0.0,
            target = TuningPreset.STANDARD.strings[1], manualString = TuningPreset.STANDARD.strings[1]
        )
        val bass = previous.withInstrument(InstrumentTunings.standardBass)
        assertEquals(TuningPreset.STANDARD, bass.preset)
        assertEquals(InstrumentTunings.standardBass.toGuitarStrings(), bass.targetStrings)
        assertEquals(TunerStatus.LISTENING, bass.status)
        assertTrue(bass.microphoneActive)
        assertNull(bass.note)
        assertNull(bass.target)
        assertNull(bass.manualString)
        assertNull(bass.frequency)
        assertNull(bass.cents)
        assertEquals(bass.targetStrings, bass.withPreset(TuningPreset.STANDARD).targetStrings)
        assertEquals(TuningPreset.CHROMATIC, bass.withInstrument(InstrumentTunings.voice).preset)
    }

    @Test fun customModeUsesSavedStringsAndNeverSuppliesSixStringDefaults() {
        val custom = InstrumentTunings.standardUkulele.copy(id = "mine", isUserCreated = true)
        val selected = TunerUiState().withInstrument(custom)
        assertEquals(TuningPreset.CUSTOM, selected.preset)
        assertEquals(custom.toGuitarStrings(), selected.targetStrings)
        assertTrue(TuningPreset.CUSTOM.strings.isEmpty())
        assertEquals(selected, selected.withPreset(TuningPreset.CUSTOM))
    }

    @Test fun chromaticModeRetainsDropDAndCapoForFretboardWithoutLockingToAString() {
        val dropD = TunerUiState(capoFret = 2).withPreset(TuningPreset.DROP_D)
        assertEquals(6, dropD.targetFor(82.4, 440.0)?.number)
        val chromatic = dropD.withPreset(TuningPreset.CHROMATIC)
        assertNull(chromatic.targetFor(82.4, 440.0))
        val tuning = chromatic.fretboardTuning(432.0)
        val notes = MusicTheoryService.buildFretboardNotes(tuning, 5, 432.0)
        assertEquals(40, notes.first { it.stringNumber == 6 && it.fret == 0 }.midi)
        assertEquals(108.0, notes.first { it.stringNumber == 6 && it.fret == 5 }.frequencyHz, 0.001)
        assertEquals(6, tuning.strings.size)
    }

    @Test fun invalidFrequencyAndReferenceDoNotCrashNoteConversion() {
        for (invalid in listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY)) {
            assertNull(NoteCalculator.fromFrequency(invalid))
            assertNull(NoteCalculator.fromFrequency(440.0, invalid))
        }
    }
}
