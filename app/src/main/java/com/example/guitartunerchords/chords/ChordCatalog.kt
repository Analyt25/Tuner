package com.example.guitartunerchords.chords

import com.example.guitartunerchords.core.music.PitchClass

/** Local chord data using one unambiguous relative-fret representation. */
object ChordCatalog {
    private val roots = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val noteNames = roots.toTypedArray()
    private data class Kind(val suffix: String, val intervals: IntArray, val eShape: IntArray, val fingers: IntArray, val difficulty: Difficulty)
    private val kinds = listOf(
        Kind("", intArrayOf(0,4,7), intArrayOf(0,2,2,1,0,0), intArrayOf(0,2,3,1,0,0), Difficulty.BEGINNER),
        Kind("m", intArrayOf(0,3,7), intArrayOf(0,2,2,0,0,0), intArrayOf(0,2,3,0,0,0), Difficulty.BEGINNER),
        Kind("7", intArrayOf(0,4,7,10), intArrayOf(0,2,0,1,0,0), intArrayOf(0,2,0,1,0,0), Difficulty.BEGINNER),
        Kind("maj7", intArrayOf(0,4,7,11), intArrayOf(0,2,1,1,0,0), intArrayOf(0,2,1,1,0,0), Difficulty.INTERMEDIATE),
        Kind("m7", intArrayOf(0,3,7,10), intArrayOf(0,2,0,0,0,0), intArrayOf(0,2,0,0,0,0), Difficulty.INTERMEDIATE),
        Kind("sus2", intArrayOf(0,2,7), intArrayOf(0,2,4,4,0,0), intArrayOf(0,2,3,4,0,0), Difficulty.BEGINNER),
        Kind("sus4", intArrayOf(0,5,7), intArrayOf(0,2,2,2,0,0), intArrayOf(0,2,3,4,0,0), Difficulty.BEGINNER),
        Kind("dim", intArrayOf(0,3,6), intArrayOf(-1,1,2,3,2,-1), intArrayOf(0,1,3,4,2,0), Difficulty.ADVANCED),
        Kind("aug", intArrayOf(0,4,8), intArrayOf(0,3,2,1,1,0), intArrayOf(0,3,2,1,1,0), Difficulty.ADVANCED),
        Kind("6", intArrayOf(0,4,7,9), intArrayOf(0,2,2,1,2,0), intArrayOf(0,2,3,1,4,0), Difficulty.INTERMEDIATE),
        Kind("m6", intArrayOf(0,3,7,9), intArrayOf(0,2,2,0,2,0), intArrayOf(0,2,3,0,4,0), Difficulty.ADVANCED),
        Kind("add9", intArrayOf(0,4,7,14), intArrayOf(0,2,4,1,0,0), intArrayOf(0,2,4,1,0,0), Difficulty.INTERMEDIATE),
        Kind("9", intArrayOf(0,4,7,10,14), intArrayOf(0,2,0,1,0,2), intArrayOf(0,2,0,1,0,3), Difficulty.ADVANCED),
        Kind("5", intArrayOf(0,7), intArrayOf(0,2,2,-1,-1,-1), intArrayOf(0,1,3,0,0,0), Difficulty.BEGINNER)
    )
    private fun rootFretOnLowE(rootIndex: Int) = (rootIndex - 4 + 12) % 12
    private fun positionFor(rootIndex: Int, kind: Kind): ChordPosition {
        val rootFret = rootFretOnLowE(rootIndex)
        if (kind.suffix == "dim") {
            val rawBase = (rootIndex - 9 + 12) % 12
            val base = if (rawBase == 0) 12 else rawBase // root on A string; use the 12th fret instead of fret zero
            return ChordPosition(base, kind.eShape.toList(), kind.fingers.toList())
        }
        if (rootFret == 0) return ChordPosition(1, kind.eShape.toList(), kind.fingers.toList())
        val frets = kind.eShape.map { if (it < 0) -1 else it + 1 }
        // Moving an open E shape up the neck reserves finger 1 for the barre.
        // A power chord uses only three strings and has no barre.
        val fingers = when (kind.suffix) {
            "" -> listOf(1, 3, 4, 2, 1, 1)
            "m" -> listOf(1, 3, 4, 1, 1, 1)
            "7" -> listOf(1, 3, 1, 2, 1, 1)
            "maj7" -> listOf(1, 4, 2, 3, 1, 1)
            "m7" -> listOf(1, 3, 1, 1, 1, 1)
            "sus2", "sus4" -> listOf(1, 2, 3, 4, 1, 1)
            "aug" -> listOf(1, 4, 3, 2, 2, 1)
            "6" -> listOf(1, 3, 3, 2, 4, 1)
            "m6" -> listOf(1, 2, 3, 1, 4, 1)
            "add9" -> listOf(1, 3, 4, 2, 1, 1)
            "9" -> listOf(1, 3, 1, 2, 1, 4)
            "5" -> listOf(1, 3, 4, 0, 0, 0)
            else -> error("Missing movable shape: ${kind.suffix}")
        }
        val bar = if (kind.suffix == "5") null else Barre(1, 0, 5)
        return ChordPosition(rootFret, frets, fingers, bar)
    }
    private val openVariants: Map<String, ChordPosition> = mapOf(
        "c-major" to ChordPosition(1, listOf(-1,3,2,0,1,0), listOf(0,3,2,0,1,0)),
        "c-m" to ChordPosition(3, listOf(-1,1,3,3,2,1), listOf(0,1,3,4,2,1), Barre(1,1,5)),
        "c-7" to ChordPosition(1, listOf(-1,3,2,3,1,0), listOf(0,3,2,4,1,0)),
        "d-major" to ChordPosition(1, listOf(-1,-1,0,2,3,2), listOf(0,0,0,1,3,2)),
        "d-m" to ChordPosition(1, listOf(-1,-1,0,2,3,1), listOf(0,0,0,2,3,1)),
        "d-7" to ChordPosition(1, listOf(-1,-1,0,2,1,2), listOf(0,0,0,2,1,3)),
        "e-major" to ChordPosition(1, listOf(0,2,2,1,0,0), listOf(0,2,3,1,0,0)),
        "e-m" to ChordPosition(1, listOf(0,2,2,0,0,0), listOf(0,2,3,0,0,0)),
        "e-7" to ChordPosition(1, listOf(0,2,0,1,0,0), listOf(0,2,0,1,0,0)),
        "f-major" to ChordPosition(1, listOf(1,3,3,2,1,1), listOf(1,3,4,2,1,1), Barre(1,0,5)),
        "f-m" to ChordPosition(1, listOf(1,3,3,1,1,1), listOf(1,3,4,1,1,1), Barre(1,0,5)),
        "g-major" to ChordPosition(1, listOf(3,2,0,0,0,3), listOf(3,2,0,0,0,4)),
        "g-7" to ChordPosition(1, listOf(3,2,0,0,0,1), listOf(3,2,0,0,0,1)),
        "a-major" to ChordPosition(1, listOf(-1,0,2,2,2,0), listOf(0,0,1,2,3,0)),
        "a-m" to ChordPosition(1, listOf(-1,0,2,2,1,0), listOf(0,0,2,3,1,0)),
        "a-7" to ChordPosition(1, listOf(-1,0,2,0,2,0), listOf(0,0,1,0,2,0)),
        "b-7" to ChordPosition(1, listOf(-1,2,1,2,0,2), listOf(0,2,1,3,0,4))
    )
    val all: List<Chord> = roots.flatMapIndexed { rootIndex, root -> kinds.map { kind ->
        val id = "${root.lowercase()}-${kind.suffix.ifEmpty { "major" }}"
        val notes = kind.intervals.map { noteNames[(rootIndex + it) % 12] }
        val base = positionFor(rootIndex, kind)
        val variants = listOfNotNull(openVariants[id], base).distinct()
        Chord(id, root, kind.suffix, root + kind.suffix, notes, kind.difficulty, variants, "")
    } }

    internal fun pianoTones(chord: Chord, flats: Boolean): List<PianoChordTone> {
        val root = PitchClass.entries[roots.indexOf(chord.root)]
        // Keep compound intervals intact: a ninth sounds 14 semitones above the root.
        val intervals = kinds.first { it.suffix == chord.suffix }.intervals
        return rootPositionTones(root, intervals, flats)
    }

    fun validate(chords: List<Chord> = all): List<String> = chords.flatMap { chord -> chord.positions.flatMap { ChordValidator.validate(chord, it) } }
}
