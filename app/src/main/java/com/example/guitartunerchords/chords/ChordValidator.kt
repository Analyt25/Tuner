package com.example.guitartunerchords.chords

/** Validates both geometry and actual pitch classes from E2 A2 D3 G3 B3 E4. */
object ChordValidator {
    private val standardMidi = intArrayOf(40, 45, 50, 55, 59, 64)
    private val noteClasses = mapOf("C" to 0, "C#" to 1, "D" to 2, "D#" to 3, "E" to 4, "F" to 5, "F#" to 6, "G" to 7, "G#" to 8, "A" to 9, "A#" to 10, "B" to 11)
    fun soundingPitchClasses(position: ChordPosition): Set<Int> = position.frets.mapIndexedNotNull { index, fret -> if (fret < 0) null else (standardMidi[index] + position.absoluteFret(index)) % 12 }.toSet()
    fun validate(chord: Chord, position: ChordPosition): List<String> {
        val errors = mutableListOf<String>()
        if (position.frets.size != 6 || position.fingers.size != 6) errors += "${chord.id}: требуется шесть струн"
        position.frets.zip(position.fingers).forEachIndexed { i, (fret, finger) ->
            if (fret < -1) errors += "${chord.id}: неверный лад"
            if (finger !in 0..4) errors += "${chord.id}: неверный палец"
            if (fret <= 0 && finger != 0) errors += "${chord.id}: X/O не имеют пальца"
        }
        position.barre?.let { bar ->
            if (bar.firstString !in 0..5 || bar.lastString !in bar.firstString..5 || bar.fret !in 1..5) errors += "${chord.id}: неверное баррэ"
        }
        val declared = chord.notes.mapNotNull { noteClasses[it] }.toSet()
        val actual = soundingPitchClasses(position)
        if (actual.isEmpty()) errors += "${chord.id}: нет звучащих струн"
        if (!declared.containsAll(actual)) errors += "${chord.id}: аппликатура содержит чужую ноту"
        if (noteClasses[chord.root] !in actual) errors += "${chord.id}: отсутствует тоника"
        return errors
    }
}
