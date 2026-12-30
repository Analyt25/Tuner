package com.example.guitartunerchords.piano

/** All physically held roots contribute to one chord, including notes shared by two triads. */
internal enum class PianoPlayMode(private val third: Int?) {
    SINGLE(null), MAJOR(4), MINOR(3), CUSTOM(null);

    fun soundingNotes(roots: Collection<Int>): Set<Int> = buildSet {
        for (root in roots) {
            add(root)
            if (third != null) {
                add(withinKeyboard(root + third))
                add(withinKeyboard(root + 7))
            }
        }
    }

    // At the top of the keyboard use inversions to keep all three pitches and the played root.
    private fun withinKeyboard(midi: Int) = if (midi > 108) midi - 12 else midi
}
