package com.example.guitartunerchords.core.music

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

data class Note(val midi: Int, val name: String, val frequency: Double)
data class GuitarString(val number: Int, val note: String, val midi: Int) {
    fun frequency(a4: Double) = NoteCalculator.frequencyForMidi(midi, a4)
}

object NoteCalculator {
    private val sharpNames = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val flatNames = arrayOf("C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B")
    fun frequencyForMidi(midi: Int, a4: Double = 440.0): Double = a4 * 2.0.pow((midi - 69) / 12.0)
    fun fromFrequency(frequency: Double, a4: Double = 440.0, flats: Boolean = false): Note? {
        if (!frequency.isFinite() || frequency <= 0.0 || !a4.isFinite() || a4 <= 0.0) return null
        val midi = (69 + 12 * ln(frequency / a4) / ln(2.0)).roundToInt()
        val names = if (flats) flatNames else sharpNames
        return Note(midi, "${names[(midi % 12 + 12) % 12]}${midi / 12 - 1}", frequencyForMidi(midi, a4))
    }
    fun cents(measured: Double, target: Double): Double = 1200 * ln(measured / target) / ln(2.0)
}

private fun guitarStrings(midis: List<Int>) = midis.mapIndexed { index, midi -> GuitarString(6 - index, NoteCalculator.fromFrequency(NoteCalculator.frequencyForMidi(midi))!!.name, midi) }
enum class TuningPreset(val strings: List<GuitarString>) {
    CHROMATIC(emptyList()), STANDARD(guitarStrings(listOf(40,45,50,55,59,64))),
    DROP_D(guitarStrings(listOf(38,45,50,55,59,64))), HALF_DOWN(guitarStrings(listOf(39,44,49,54,58,63))),
    WHOLE_DOWN(guitarStrings(listOf(38,43,48,53,57,62))), OPEN_G(guitarStrings(listOf(38,43,50,55,59,62))),
    OPEN_D(guitarStrings(listOf(38,45,50,54,57,62))), DADGAD(guitarStrings(listOf(38,45,50,55,57,62))),
    CUSTOM(emptyList())
}

fun nearestString(frequency: Double, tuning: TuningPreset, a4: Double): GuitarString? =
    nearestString(frequency, tuning.strings, a4)

fun nearestString(frequency: Double, strings: List<GuitarString>, a4: Double): GuitarString? =
    strings.minByOrNull { kotlin.math.abs(NoteCalculator.cents(frequency, it.frequency(a4))) }

fun stringsWithCapo(strings: List<GuitarString>, capoFret: Int): List<GuitarString> {
    require(capoFret in 0..12) { "Capo fret must be from 0 to 12" }
    return strings.map { string ->
        val midi = string.midi + capoFret
        GuitarString(string.number, NoteCalculator.fromFrequency(NoteCalculator.frequencyForMidi(midi))!!.name, midi)
    }
}

fun InstrumentTuning.toGuitarStrings(capoFret: Int = 0): List<GuitarString> = stringsWithCapo(
    stringsInPhysicalOrder().map { string -> GuitarString(string.number, string.note.display().replace('♯', '#'), MusicTheoryService.midiFor(string.note)) },
    capoFret
)
