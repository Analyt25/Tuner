package com.example.guitartunerchords.piano

/** Horizontal dimensions are in white-key widths, shared by drawing and touch handling. */
internal data class PianoKey(val midi: Int, val left: Float, val black: Boolean) {
    val width get() = if (black) BLACK_WIDTH else 1f
    val height get() = if (black) .61f else 1f

    companion object {
        const val BLACK_WIDTH = .62f
    }
}

internal class PianoKeyboard private constructor(
    val first: Int,
    val last: Int,
    val previousStart: Int?,
    val nextStart: Int?,
    private val idleOctaves: IntRange
) {
    // The automatic layout also serves the scale diagrams.
    constructor(octave: Int, wide: Boolean) : this(
        first = octaveStart(octave),
        last = minOf(108, 12 * (maxOf(octave, 1) + if (wide) 3 else 2)),
        previousStart = if (octave > OCTAVES.first) octaveStart(octave - 1) else null,
        nextStart = if (octave < OCTAVES.last) octaveStart(octave + 1) else null,
        idleOctaves = octave..minOf(octave + if (wide) 1 else 0, OCTAVES.last)
    )

    val octave = idleOctaves.first
    val layout = PianoKeyLayout(first, last)
    val keys get() = layout.keys
    val whiteCount get() = layout.whiteCount
    fun noteAt(x: Float, y: Float) = layout.noteAt(x, y)

    /** The top C belongs to the next octave, including the piano's final C8. */
    fun displayedOctaves(lastNote: Int?): IntRange {
        if (lastNote != null && lastNote in first..last) {
            val played = lastNote / 12 - 1
            return played..played
        }
        return idleOctaves
    }

    companion object {
        val OCTAVES = 0..7
        val WHITE_KEY_COUNTS = 5..22
        private val whiteNotes = (21..108).filterNot(::isBlack)

        private fun octaveStart(octave: Int): Int {
            require(octave in OCTAVES)
            return if (octave == 0) 21 else 12 * (octave + 1)
        }

        fun forPlaying(startMidi: Int, wide: Boolean, whiteKeys: Int?): PianoKeyboard {
            require(startMidi in 21..108)
            if (whiteKeys == null) return PianoKeyboard((startMidi / 12 - 1).coerceIn(OCTAVES), wide)
            require(whiteKeys in WHITE_KEY_COUNTS)
            // Overlap pages by at least one white key, so a black key can never fall
            // between two pages. For less than an octave, add a page starting on F.
            val lastStart = whiteNotes.size - whiteKeys
            val starts = (0..lastStart).filter { index ->
                val pitch = whiteNotes[index] % 12
                index == 0 || index == lastStart || pitch == 0 || (whiteKeys < 8 && pitch == 5)
            }
            val page = starts.indexOfLast { whiteNotes[it] <= startMidi }
            val first = whiteNotes[starts[page]]
            val last = whiteNotes[starts[page] + whiteKeys - 1]
            return PianoKeyboard(
                first = first,
                last = last,
                previousStart = starts.getOrNull(page - 1)?.let { whiteNotes[it] },
                nextStart = starts.getOrNull(page + 1)?.let { whiteNotes[it] },
                idleOctaves = (first / 12 - 1)..((last - 1) / 12 - 1)
            )
        }
    }
}

/** Include both neighbouring white keys at a black boundary so the key is never clipped. */
internal class PianoKeyLayout(firstMidi: Int, lastMidi: Int) {
    val keys: List<PianoKey>
    val whiteCount: Int

    init {
        require(firstMidi in 21..108 && lastMidi in firstMidi..108)
        val first = if (isBlack(firstMidi)) firstMidi - 1 else firstMidi
        val last = if (isBlack(lastMidi)) lastMidi + 1 else lastMidi
        val white = mutableListOf<PianoKey>()
        val black = mutableListOf<PianoKey>()
        for (midi in first..last) {
            if (isBlack(midi)) black += PianoKey(midi, white.size - PianoKey.BLACK_WIDTH / 2, true)
            else white += PianoKey(midi, white.size.toFloat(), false)
        }
        whiteCount = white.size
        keys = white + black
    }

    /** Coordinates are fractions of the entire key bed. The topmost key wins. */
    fun noteAt(x: Float, y: Float): Int? {
        if (x < 0f || x >= 1f || y < 0f || y >= 1f) return null
        val position = x * whiteCount
        return keys.lastOrNull { y < it.height && position >= it.left && position < it.left + it.width }?.midi
    }
}

private fun isBlack(midi: Int) = when (midi % 12) {
    1, 3, 6, 8, 10 -> true
    else -> false
}
