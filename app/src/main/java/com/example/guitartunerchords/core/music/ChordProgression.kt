package com.example.guitartunerchords.core.music

data class ParsedChord(
    val root: PitchClass,
    /** The suffix is kept intact so extensions unsupported by the current chord catalogue survive transposition. */
    val suffix: String = "",
    val bass: PitchClass? = null
) {
    fun display(preference: AccidentalPreference = AccidentalPreference.SHARPS): String = buildString {
        append(root.display(preference))
        append(suffix)
        bass?.let { append('/').append(it.display(preference)) }
    }
}

data class ChordParseResult(val chords: List<ParsedChord>, val invalidTokens: List<String>) {
    val isValid: Boolean get() = chords.isNotEmpty() && invalidTokens.isEmpty()
}

/** Parses ordinary chord charts while keeping the original chord extensions and slash-bass notation. */
object ChordProgressionParser {
    private val tokenPattern = Regex("^([A-G])([#b]?)([^/]*)(?:/([A-G])([#b]?))?$")

    fun parse(input: String): ChordParseResult {
        val chords = mutableListOf<ParsedChord>()
        val invalid = mutableListOf<String>()
        input.split(Regex("[\\s,|]+"))
            .filter(String::isNotBlank)
            .forEach { rawToken ->
                parseToken(rawToken)?.let(chords::add) ?: invalid.add(rawToken)
            }
        return ChordParseResult(chords, invalid)
    }

    fun transpose(chord: ParsedChord, semitones: Int): ParsedChord = chord.copy(
        root = MusicTheoryService.transpose(chord.root, semitones),
        bass = chord.bass?.let { MusicTheoryService.transpose(it, semitones) }
    )

    fun transpose(chords: List<ParsedChord>, semitones: Int): List<ParsedChord> =
        chords.map { transpose(it, semitones) }

    private fun parseToken(token: String): ParsedChord? {
        val normalized = token.trim().replace('♯', '#').replace('♭', 'b')
        val match = tokenPattern.matchEntire(normalized) ?: return null
        val root = pitchClass(match.groupValues[1], match.groupValues[2]) ?: return null
        val bass = if (match.groupValues[4].isEmpty()) null
        else pitchClass(match.groupValues[4], match.groupValues[5]) ?: return null
        return ParsedChord(root, match.groupValues[3], bass)
    }

    private fun pitchClass(letter: String, accidental: String): PitchClass? = when (letter + accidental) {
        "C" -> PitchClass.C
        "C#", "Db" -> PitchClass.C_SHARP
        "D" -> PitchClass.D
        "D#", "Eb" -> PitchClass.D_SHARP
        "E", "Fb" -> PitchClass.E
        "E#", "F" -> PitchClass.F
        "F#", "Gb" -> PitchClass.F_SHARP
        "G" -> PitchClass.G
        "G#", "Ab" -> PitchClass.G_SHARP
        "A" -> PitchClass.A
        "A#", "Bb" -> PitchClass.A_SHARP
        "B", "Cb" -> PitchClass.B
        else -> null
    }
}

data class CapoChordForm(
    val soundingChord: ParsedChord,
    val playedForm: ParsedChord,
    val usesOpenForm: Boolean
)

data class CapoSuggestion(
    val capoFret: Int,
    val forms: List<CapoChordForm>,
    val openFormCount: Int,
    val barreFormCount: Int,
    val score: Int
)

/** Scores lower capos and open C/A/G/E/D forms above barre-dependent alternatives. */
object CapoAdvisor {
    val defaultOpenFormRoots: Set<PitchClass> = setOf(
        PitchClass.C, PitchClass.A, PitchClass.G, PitchClass.E, PitchClass.D
    )

    fun rankSuggestions(
        chords: List<ParsedChord>,
        openFormRoots: Set<PitchClass> = defaultOpenFormRoots,
        allowBarre: Boolean = true,
        maxCapoFret: Int = 12
    ): List<CapoSuggestion> {
        require(maxCapoFret in 0..12) { "Maximum capo fret must be from 0 to 12" }
        if (chords.isEmpty()) return emptyList()
        return (0..maxCapoFret).mapNotNull { capoFret ->
            val forms = chords.map { sounding ->
                val form = ChordProgressionParser.transpose(sounding, -capoFret)
                CapoChordForm(sounding, form, form.root in openFormRoots)
            }
            val open = forms.count(CapoChordForm::usesOpenForm)
            val barre = forms.size - open
            if (!allowBarre && barre > 0) null
            else CapoSuggestion(
                capoFret = capoFret,
                forms = forms,
                openFormCount = open,
                barreFormCount = barre,
                score = open * 100 - barre * 30 - capoFret * 2
            )
        }.sortedWith(compareByDescending<CapoSuggestion> { it.score }.thenBy { it.capoFret })
    }
}
