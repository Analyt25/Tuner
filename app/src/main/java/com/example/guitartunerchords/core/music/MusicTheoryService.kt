package com.example.guitartunerchords.core.music

import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/** Android-independent equal-temperament calculations shared by tuner, fretboard and exercises. */
object MusicTheoryService {
    const val DEFAULT_A4_HZ = 440.0
    const val A4_MIDI = 69

    fun noteFromMidi(midi: Int): MusicalNote = MusicalNote(
        pitchClass = PitchClass.entries[Math.floorMod(midi, 12)],
        octave = Math.floorDiv(midi, 12) - 1
    )

    fun midiFor(note: MusicalNote): Int = (note.octave + 1) * 12 + note.pitchClass.semitonesFromC

    fun frequencyForMidi(midi: Int, a4Hz: Double = DEFAULT_A4_HZ): Double {
        requireValidA4(a4Hz)
        return a4Hz * 2.0.pow((midi - A4_MIDI) / 12.0)
    }

    fun frequencyFor(note: MusicalNote, a4Hz: Double = DEFAULT_A4_HZ): Double =
        frequencyForMidi(midiFor(note), a4Hz)

    fun nearestNoteForFrequency(frequencyHz: Double, a4Hz: Double = DEFAULT_A4_HZ): NearestNote {
        require(frequencyHz > 0.0 && frequencyHz.isFinite()) { "Frequency must be positive" }
        requireValidA4(a4Hz)
        val midi = (A4_MIDI + 12.0 * ln(frequencyHz / a4Hz) / ln(2.0)).roundToInt()
        val targetFrequency = frequencyForMidi(midi, a4Hz)
        return NearestNote(noteFromMidi(midi), midi, targetFrequency, centsDeviation(frequencyHz, targetFrequency))
    }

    fun centsDeviation(measuredFrequencyHz: Double, targetFrequencyHz: Double): Double {
        require(measuredFrequencyHz > 0.0 && measuredFrequencyHz.isFinite()) { "Measured frequency must be positive" }
        require(targetFrequencyHz > 0.0 && targetFrequencyHz.isFinite()) { "Target frequency must be positive" }
        return 1200.0 * ln(measuredFrequencyHz / targetFrequencyHz) / ln(2.0)
    }

    fun transpose(note: MusicalNote, semitones: Int): MusicalNote = noteFromMidi(midiFor(note) + semitones)

    fun transpose(pitchClass: PitchClass, semitones: Int): PitchClass =
        PitchClass.entries[Math.floorMod(pitchClass.semitonesFromC + semitones, 12)]

    fun transpose(chord: MusicalChord, semitones: Int): MusicalChord =
        chord.copy(root = transpose(chord.root, semitones))

    fun intervalBetween(from: MusicalNote, to: MusicalNote): Interval =
        Interval.fromSemitones(midiFor(to) - midiFor(from))

    fun intervalBetween(from: PitchClass, to: PitchClass): Interval =
        Interval.fromSemitones(Math.floorMod(to.semitonesFromC - from.semitonesFromC, 12))

    fun buildScale(root: PitchClass, type: ScaleType): List<PitchClass> =
        type.intervals.map { transpose(root, it) }

    fun buildChord(root: PitchClass, type: ChordType): List<PitchClass> =
        type.intervals.map { transpose(root, it) }

    /** Compact chromatic degree label used when a fretboard is shown relative to a tonic. */
    fun degreeLabel(root: PitchClass, pitchClass: PitchClass): String = when (
        Math.floorMod(pitchClass.semitonesFromC - root.semitonesFromC, 12)
    ) {
        0 -> "1"
        1 -> "♭2"
        2 -> "2"
        3 -> "♭3"
        4 -> "3"
        5 -> "4"
        6 -> "♭5"
        7 -> "5"
        8 -> "♭6"
        9 -> "6"
        10 -> "♭7"
        else -> "7"
    }

    fun buildFretboardNotes(
        tuning: InstrumentTuning,
        fretCount: Int,
        a4Hz: Double = DEFAULT_A4_HZ
    ): List<FretboardNote> {
        require(fretCount >= 0) { "Fret count cannot be negative" }
        return tuning.strings.flatMap { string ->
            val openMidi = midiFor(string.note)
            (0..fretCount).map { fret ->
                val midi = openMidi + fret
                FretboardNote(string.number, fret, noteFromMidi(midi), midi, frequencyForMidi(midi, a4Hz))
            }
        }
    }

    /** Returns the actual sounding tuning; the original tuning remains unchanged. */
    fun applyCapo(
        tuning: InstrumentTuning,
        capoFret: Int,
        a4Hz: Double = DEFAULT_A4_HZ
    ): InstrumentTuning {
        require(capoFret in 0..12) { "Capo fret must be from 0 to 12" }
        return tuning.copy(
            id = "${tuning.id}-capo-$capoFret",
            name = if (capoFret == 0) tuning.name else "${tuning.name} capo $capoFret",
            strings = tuning.strings.map { string ->
                val soundingNote = transpose(string.note, capoFret)
                string.copy(note = soundingNote, targetFrequencyHz = frequencyFor(soundingNote, a4Hz))
            }
        )
    }

    /** Converts a sounding chord into the open-chord form played behind a capo. */
    fun chordFormForCapo(soundingChord: MusicalChord, capoFret: Int): MusicalChord {
        require(capoFret in 0..12) { "Capo fret must be from 0 to 12" }
        return transpose(soundingChord, -capoFret)
    }

    fun soundingChordForCapo(chordForm: MusicalChord, capoFret: Int): MusicalChord {
        require(capoFret in 0..12) { "Capo fret must be from 0 to 12" }
        return transpose(chordForm, capoFret)
    }

    private fun requireValidA4(a4Hz: Double) {
        require(a4Hz > 0.0 && a4Hz.isFinite()) { "A4 frequency must be positive" }
    }
}

/** Built-in instrument profiles are data, so later screens can use them without UI-specific rules. */
object InstrumentTunings {
    val standardGuitar: InstrumentTuning = tuning(
        id = "guitar-standard",
        name = "Standard guitar",
        midis = listOf(6 to 40, 5 to 45, 4 to 50, 3 to 55, 2 to 59, 1 to 64)
    )
    val standardSevenStringGuitar: InstrumentTuning = tuning(
        id = "guitar-seven-standard",
        name = "Standard 7-string guitar",
        midis = listOf(7 to 35, 6 to 40, 5 to 45, 4 to 50, 3 to 55, 2 to 59, 1 to 64)
    )
    val standardEightStringGuitar: InstrumentTuning = tuning(
        id = "guitar-eight-standard",
        name = "Standard 8-string guitar",
        midis = listOf(8 to 30, 7 to 35, 6 to 40, 5 to 45, 4 to 50, 3 to 55, 2 to 59, 1 to 64)
    )
    val standardBass: InstrumentTuning = tuning(
        id = "bass-standard",
        name = "Standard bass",
        midis = listOf(4 to 28, 3 to 33, 2 to 38, 1 to 43)
    )
    val standardFiveStringBass: InstrumentTuning = tuning(
        id = "bass-five-standard",
        name = "Standard 5-string bass",
        midis = listOf(5 to 23, 4 to 28, 3 to 33, 2 to 38, 1 to 43)
    )
    val standardUkulele: InstrumentTuning = tuning(
        id = "ukulele-standard",
        name = "Standard ukulele",
        midis = listOf(4 to 67, 3 to 60, 2 to 64, 1 to 69)
    )
    val voice: InstrumentTuning = InstrumentTuning(
        id = "voice",
        name = "Voice",
        strings = emptyList(),
        isChromatic = true
    )

    val all: List<InstrumentTuning> = listOf(
        standardGuitar,
        standardSevenStringGuitar,
        standardEightStringGuitar,
        standardBass,
        standardFiveStringBass,
        standardUkulele,
        voice
    )

    private fun tuning(id: String, name: String, midis: List<Pair<Int, Int>>): InstrumentTuning =
        InstrumentTuning(
            id = id,
            name = name,
            strings = midis.map { (number, midi) ->
                val note = MusicTheoryService.noteFromMidi(midi)
                InstrumentString(number, note, MusicTheoryService.frequencyFor(note))
            }
        )
}
