package com.example.guitartunerchords.chords

enum class Difficulty { BEGINNER, INTERMEDIATE, ADVANCED }

/** A fret is relative to [baseFret]: 0 is open, -1 is muted, 1 is the displayed first fret. */
data class Barre(val fret: Int, val firstString: Int, val lastString: Int) {
    init { require(fret in 1..5); require(firstString in 0..5 && lastString in firstString..5) }
}
data class ChordPosition(val baseFret: Int, val frets: List<Int>, val fingers: List<Int>, val barre: Barre? = null) {
    init { require(baseFret >= 1); require(frets.size == 6 && fingers.size == 6); require(frets.all { it >= -1 }); require(fingers.all { it in 0..4 }) }
    fun absoluteFret(stringIndex: Int): Int = frets[stringIndex].let { if (it <= 0) it else baseFret + it - 1 }
}
data class Chord(val id: String, val root: String, val suffix: String, val displayName: String, val notes: List<String>, val difficulty: Difficulty, val positions: List<ChordPosition>, val description: String, val aliases: List<String> = emptyList())
