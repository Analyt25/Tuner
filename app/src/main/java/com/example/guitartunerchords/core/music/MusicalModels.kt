package com.example.guitartunerchords.core.music

/** The twelve pitch classes in equal temperament, represented by their MIDI semitone offset. */
enum class PitchClass(val semitonesFromC: Int) {
    C(0), C_SHARP(1), D(2), D_SHARP(3), E(4), F(5),
    F_SHARP(6), G(7), G_SHARP(8), A(9), A_SHARP(10), B(11);

    fun display(preference: AccidentalPreference): String = when (this) {
        C -> "C"
        C_SHARP -> if (preference == AccidentalPreference.SHARPS) "C♯" else "D♭"
        D -> "D"
        D_SHARP -> if (preference == AccidentalPreference.SHARPS) "D♯" else "E♭"
        E -> "E"
        F -> "F"
        F_SHARP -> if (preference == AccidentalPreference.SHARPS) "F♯" else "G♭"
        G -> "G"
        G_SHARP -> if (preference == AccidentalPreference.SHARPS) "G♯" else "A♭"
        A -> "A"
        A_SHARP -> if (preference == AccidentalPreference.SHARPS) "A♯" else "B♭"
        B -> "B"
    }
}

enum class AccidentalPreference { SHARPS, FLATS }

data class MusicalNote(val pitchClass: PitchClass, val octave: Int) {
    fun display(preference: AccidentalPreference = AccidentalPreference.SHARPS): String =
        "${pitchClass.display(preference)}$octave"
}

/** Intervals are stored as ascending semitone distances within one octave. */
enum class Interval(val semitones: Int) {
    UNISON(0),
    MINOR_SECOND(1),
    MAJOR_SECOND(2),
    MINOR_THIRD(3),
    MAJOR_THIRD(4),
    PERFECT_FOURTH(5),
    TRITONE(6),
    PERFECT_FIFTH(7),
    MINOR_SIXTH(8),
    MAJOR_SIXTH(9),
    MINOR_SEVENTH(10),
    MAJOR_SEVENTH(11),
    OCTAVE(12);

    companion object {
        fun fromSemitones(semitones: Int): Interval {
            val normalized = semitones.coerceAtLeast(0)
            val withinOctave = normalized % 12
            return if (normalized > 0 && withinOctave == 0) OCTAVE
            else entries.first { it.semitones == withinOctave }
        }
    }
}

enum class ScaleType(val intervals: List<Int>) {
    MAJOR(listOf(0, 2, 4, 5, 7, 9, 11)),
    NATURAL_MINOR(listOf(0, 2, 3, 5, 7, 8, 10)),
    HARMONIC_MINOR(listOf(0, 2, 3, 5, 7, 8, 11)),
    MELODIC_MINOR(listOf(0, 2, 3, 5, 7, 9, 11)),
    MAJOR_PENTATONIC(listOf(0, 2, 4, 7, 9)),
    MINOR_PENTATONIC(listOf(0, 3, 5, 7, 10)),
    BLUES(listOf(0, 3, 5, 6, 7, 10)),
    DORIAN(listOf(0, 2, 3, 5, 7, 9, 10)),
    PHRYGIAN(listOf(0, 1, 3, 5, 7, 8, 10)),
    LYDIAN(listOf(0, 2, 4, 6, 7, 9, 11)),
    MIXOLYDIAN(listOf(0, 2, 4, 5, 7, 9, 10)),
    LOCRIAN(listOf(0, 1, 3, 5, 6, 8, 10))
}

enum class ChordType(val intervals: List<Int>) {
    MAJOR(listOf(0, 4, 7)),
    MINOR(listOf(0, 3, 7)),
    DIMINISHED(listOf(0, 3, 6)),
    AUGMENTED(listOf(0, 4, 8)),
    SUS2(listOf(0, 2, 7)),
    SUS4(listOf(0, 5, 7)),
    DOMINANT_SEVENTH(listOf(0, 4, 7, 10)),
    MAJOR_SEVENTH(listOf(0, 4, 7, 11)),
    MINOR_SEVENTH(listOf(0, 3, 7, 10)),
    DIMINISHED_SEVENTH(listOf(0, 3, 6, 9)),
    HALF_DIMINISHED_SEVENTH(listOf(0, 3, 6, 10))
}

data class MusicalChord(val root: PitchClass, val type: ChordType)

data class InstrumentString(
    val number: Int,
    val note: MusicalNote,
    val targetFrequencyHz: Double
) {
    init {
        require(number > 0) { "String number must be positive" }
        require(targetFrequencyHz > 0.0 && targetFrequencyHz.isFinite()) { "Target frequency must be positive" }
    }
}

data class InstrumentTuning(
    val id: String,
    val name: String,
    val strings: List<InstrumentString>,
    val isUserCreated: Boolean = false,
    /** Voice-like profiles recognise any pitch rather than tuning fixed strings. */
    val isChromatic: Boolean = false
) {
    init {
        require(id.isNotBlank()) { "Tuning id cannot be blank" }
        require(name.isNotBlank()) { "Tuning name cannot be blank" }
        require(isChromatic || strings.isNotEmpty()) { "A tuning needs at least one string" }
        require(strings.map(InstrumentString::number).distinct().size == strings.size) {
            "String numbers must be unique"
        }
    }

    /**
     * The physical order used by the tuner and neck visuals: thick/numbered-last
     * string first, through to string 1. This is intentionally unrelated to pitch,
     * because re-entrant tunings such as G4-C4-E4-A4 are not monotonic by frequency.
     */
    fun stringsInPhysicalOrder(): List<InstrumentString> = strings.sortedByDescending(InstrumentString::number)
}

data class FretboardNote(
    val stringNumber: Int,
    val fret: Int,
    val note: MusicalNote,
    val midi: Int,
    val frequencyHz: Double
) {
    init { require(fret >= 0) { "Fret cannot be negative" } }
}

data class NearestNote(
    val note: MusicalNote,
    val midi: Int,
    val targetFrequencyHz: Double,
    val centsDeviation: Double
)
