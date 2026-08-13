package com.example.guitartunerchords

import com.example.guitartunerchords.chords.ChordCatalog
import com.example.guitartunerchords.chords.InstrumentChordVoicing
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.core.music.toGuitarStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class InstrumentChordVoicingTest {
    @Test
    fun cMajorUsesTheStandardFourStringUkuleleShape() {
        val chord = ChordCatalog.all.first { it.id == "c-major" }

        val voicing = InstrumentChordVoicing.lowPosition(
            chord,
            InstrumentTunings.standardUkulele.toGuitarStrings()
        )

        assertNotNull(voicing)
        assertEquals(listOf(0, 0, 0, 3), voicing!!.frets)
    }

    @Test
    fun dropDTuningUsesTheSelectedOpenStringNotes() {
        val chord = ChordCatalog.all.first { it.id == "d-major" }

        val voicing = InstrumentChordVoicing.lowPosition(chord, TuningPreset.DROP_D.strings)

        assertNotNull(voicing)
        assertEquals(6, voicing!!.frets.size)
        assertEquals(0, voicing.frets.first())
    }
}
