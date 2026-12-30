package com.example.guitartunerchords.chords

import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType

internal data class PianoChordTone(val midi: Int, val name: String, val octave: Int, val degree: String)

private const val LETTERS = "CDEFGAB"
private const val MIDDLE_C = 60

private fun naturalOffset(step: Int) = ScaleType.MAJOR.intervals[step % 7] + 12 * (step / 7)
private fun accidental(offset: Int) = if (offset >= 0) "♯".repeat(offset) else "♭".repeat(-offset)

/** Also recognize written chord tones such as E♯ and F♯♯ when searching by note. */
internal fun chordSearchPitch(token: String): PitchClass? {
    val letter = LETTERS.indexOf(token.firstOrNull()?.uppercaseChar() ?: return null)
    if (letter < 0) return null
    val offset = when (token.drop(1).lowercase()) {
        "" -> 0
        "#", "♯" -> 1
        "##", "♯♯" -> 2
        "b", "♭" -> -1
        "bb", "♭♭" -> -2
        else -> return null
    }
    return PitchClass.entries[Math.floorMod(naturalOffset(letter) + offset, 12)]
}

/** Spell each chord member by its degree. A minor third above C is E♭ even in sharp display mode. */
internal fun rootPositionTones(root: PitchClass, intervals: IntArray, flats: Boolean): List<PianoChordTone> {
    val preference = if (flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val rootLetter = LETTERS.indexOf(root.display(preference).first())
    return intervals.map { semitones ->
        val degree = when (semitones) {
            0 -> 1
            2 -> 2
            3, 4 -> 3
            5 -> 4
            6, 7, 8 -> 5
            9 -> 6
            10, 11 -> 7
            14 -> 9
            else -> error("Unsupported chord interval: $semitones")
        }
        val step = rootLetter + degree - 1
        val offset = root.semitonesFromC + semitones
        PianoChordTone(
            midi = MIDDLE_C + offset,
            name = LETTERS[step % 7] + accidental(offset - naturalOffset(step)),
            octave = 4 + step / 7,
            degree = accidental(semitones - naturalOffset(degree - 1)) + degree
        )
    }
}
