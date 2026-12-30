package com.example.guitartunerchords.piano

/** Source stereo frames at 32 kHz. Blend the final FADE frames into the first
 * FADE frames, then continue at start + FADE, preserving the fractional cursor. */
internal data class PianoSustain(val start: Int, val end: Int) {
    companion object {
        const val FADE = 1024

        fun forRoot(root: Int): PianoSustain {
            require(root in PianoSamples.FIRST..108 && (root - PianoSamples.FIRST) % 3 == 0)
            return loops[(root - PianoSamples.FIRST) / 3]
        }

        // Generated from the packaged WAVs by tools/prepare_piano_sustain.py.
        private val loops = arrayOf(
            PianoSustain(34432, 43591), // 21
            PianoSustain(36280, 46110), // 24
            PianoSustain(31984, 39589), // 27
            PianoSustain(36392, 42951), // 30
            PianoSustain(35680, 40774), // 33
            PianoSustain(13976, 18909), // 36
            PianoSustain(17872, 22998), // 39
            PianoSustain(32008, 37177), // 42
            PianoSustain(13888, 18973), // 45
            PianoSustain(19765, 24701), // 48
            PianoSustain(26154, 31088), // 51
            PianoSustain(25888, 30889), // 54
            PianoSustain(25365, 30316), // 57
            PianoSustain(12298, 17235), // 60
            PianoSustain(8960, 13892), // 63
            PianoSustain(11968, 16882), // 66
            PianoSustain(9088, 13963), // 69
            PianoSustain(9536, 14413), // 72
            PianoSustain(19456, 24389), // 75
            PianoSustain(12224, 17096), // 78
            PianoSustain(11664, 16544), // 81
            PianoSustain(15200, 20080), // 84
            PianoSustain(9776, 14661), // 87
            PianoSustain(15360, 20257), // 90
            PianoSustain(11498, 14266), // 93
            PianoSustain(6101, 9156), // 96
            PianoSustain(3264, 5893), // 99
            PianoSustain(5290, 11430), // 102
            PianoSustain(4245, 7585), // 105
            PianoSustain(2688, 5278), // 108
        )
    }
}
