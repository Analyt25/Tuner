package com.example.guitartunerchords

import com.example.guitartunerchords.chords.ChordCatalog
import com.example.guitartunerchords.chords.PianoChordTone
import com.example.guitartunerchords.chords.chordSearchPitch
import org.junit.Assert.assertEquals
import org.junit.Test

class PianoChordTest {
    private val intervals = mapOf(
        "" to listOf(0, 4, 7),
        "m" to listOf(0, 3, 7),
        "7" to listOf(0, 4, 7, 10),
        "maj7" to listOf(0, 4, 7, 11),
        "m7" to listOf(0, 3, 7, 10),
        "sus2" to listOf(0, 2, 7),
        "sus4" to listOf(0, 5, 7),
        "dim" to listOf(0, 3, 6),
        "aug" to listOf(0, 4, 8),
        "6" to listOf(0, 4, 7, 9),
        "m6" to listOf(0, 3, 7, 9),
        "add9" to listOf(0, 4, 7, 14),
        "9" to listOf(0, 4, 7, 10, 14),
        "5" to listOf(0, 7)
    )

    @Test fun allRootsAndIntervalsMatchTheCatalogInBothSpellings() {
        val roots = "C C# D D# E F F# G G# A A# B".split(" ")
        assertEquals(roots.size * intervals.size, ChordCatalog.all.size)
        for (chord in ChordCatalog.all) {
            val rootMidi = 60 + roots.indexOf(chord.root)
            for (flats in listOf(false, true)) {
                val tones = ChordCatalog.pianoTones(chord, flats)
                assertEquals(chord.id, intervals.getValue(chord.suffix).map { rootMidi + it }, tones.map { it.midi })
                assertEquals(chord.id, chord.notes, tones.map { roots[it.midi % 12] })
                assertEquals(chord.id, tones.map { it.midi }, tones.map { writtenMidi(it) })
                assertEquals(chord.id, tones.map { it.midi % 12 }, tones.map { chordSearchPitch(it.name)?.semitonesFromC })
            }
        }
    }

    @Test fun ninthsKeepTheirOctaveAndOnlyDominantNinthsAddTheSeventh() {
        assertEquals(listOf(71, 75, 78, 81, 85), tones("b-9").map { it.midi })
        assertEquals(listOf("1", "3", "5", "♭7", "9"), tones("b-9").map { it.degree })
        assertEquals(listOf(71, 75, 78, 85), tones("b-add9").map { it.midi })
        assertEquals(listOf("1", "3", "5", "9"), tones("b-add9").map { it.degree })
        assertEquals(listOf("1", "2", "5"), tones("b-sus2").map { it.degree })
    }

    @Test fun noteNamesReflectTheChordDegree() {
        assertEquals(listOf("C", "E♭", "G♭"), tones("c-dim").map { it.name })
        assertEquals(listOf("C", "E", "G♯"), tones("c-aug").map { it.name })
        assertEquals(listOf("C♯", "E♯", "G♯"), tones("c#-major").map { it.name })
        assertEquals(listOf("D♭", "F", "A♭"), tones("c#-major", flats = true).map { it.name })
        assertEquals(listOf("B", "D♯", "F♯♯"), tones("b-aug").map { it.name })
    }

    private fun tones(id: String, flats: Boolean = false) =
        ChordCatalog.pianoTones(ChordCatalog.all.first { it.id == id }, flats)

    private fun writtenMidi(tone: PianoChordTone): Int {
        val natural = "C D EF G A B".indexOf(tone.name.first())
        val alteration = tone.name.count { it == '♯' } - tone.name.count { it == '♭' }
        return (tone.octave + 1) * 12 + natural + alteration
    }
}
