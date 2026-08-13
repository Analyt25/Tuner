package com.example.guitartunerchords.chords

import com.example.guitartunerchords.core.music.GuitarString

/** A compact, playable chord shape for the instrument and sounding tuning currently selected. */
data class InstrumentChordPosition(
    val frets: List<Int>,
    val baseFret: Int = 1
) {
    init {
        require(frets.isNotEmpty())
        require(frets.all { it in -1..MAX_FRET })
    }

    companion object { const val MAX_FRET = 5 }
}

/**
 * Builds a low-position voicing from chord tones and the selected open strings. It intentionally
 * favours open/low frets, so the same catalogue works for guitar, ukulele, bass and custom tunings.
 */
object InstrumentChordVoicing {
    fun lowPosition(chord: Chord, strings: List<GuitarString>): InstrumentChordPosition? {
        if (strings.isEmpty()) return null
        val chordTones = chord.notes.mapNotNull(::pitchClass).toSet()
        val root = pitchClass(chord.root) ?: return null
        if (chordTones.isEmpty()) return null

        val frets = strings.map { string ->
            (0..InstrumentChordPosition.MAX_FRET).firstOrNull { fret ->
                Math.floorMod(string.midi + fret, 12) in chordTones
            } ?: -1
        }.toMutableList()

        if (frets.indices.none { index -> frets[index] >= 0 && Math.floorMod(strings[index].midi + frets[index], 12) == root }) {
            val rootOption = strings.indices.flatMap { index ->
                (0..InstrumentChordPosition.MAX_FRET)
                    .filter { fret -> Math.floorMod(strings[index].midi + fret, 12) == root }
                    .map { fret -> index to fret }
            }.minWithOrNull(compareBy<Pair<Int, Int>> { it.second }.thenBy { it.first })
            rootOption?.let { (index, fret) -> frets[index] = fret }
        }
        return frets.takeIf { it.any { fret -> fret >= 0 } }?.let(::InstrumentChordPosition)
    }

    private fun pitchClass(note: String): Int? = when (note.replace('♯', '#').replace('♭', 'b')) {
        "C", "B#" -> 0
        "C#", "Db" -> 1
        "D" -> 2
        "D#", "Eb" -> 3
        "E", "Fb" -> 4
        "F", "E#" -> 5
        "F#", "Gb" -> 6
        "G" -> 7
        "G#", "Ab" -> 8
        "A" -> 9
        "A#", "Bb" -> 10
        "B", "Cb" -> 11
        else -> null
    }
}
