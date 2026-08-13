package com.example.guitartunerchords

import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.CapoAdvisor
import com.example.guitartunerchords.core.music.ChordProgressionParser
import com.example.guitartunerchords.core.music.ParsedChord
import com.example.guitartunerchords.core.music.PitchClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordProgressionTest {
    @Test fun parserHandlesSeparatorsAccidentalsExtensionsAndSlashBass() {
        val result = ChordProgressionParser.parse("C  G, Am | F♯m7/C♯  Bbmaj7")

        assertTrue(result.invalidTokens.isEmpty())
        assertEquals(
            listOf("C", "G", "Am", "G♭m7/D♭", "B♭maj7"),
            result.chords.map { it.display(AccidentalPreference.FLATS) }
        )
    }

    @Test fun parserReportsInvalidTokensWithoutDiscardingValidChords() {
        val result = ChordProgressionParser.parse("C H7 Am")

        assertEquals(listOf("C", "Am"), result.chords.map { it.display() })
        assertEquals(listOf("H7"), result.invalidTokens)
        assertFalse(result.isValid)
    }

    @Test fun transpositionPreservesExtensionsAndSlashBass() {
        val original = ParsedChord(PitchClass.C, "maj7", PitchClass.E)

        assertEquals("Dmaj7/F♯", ChordProgressionParser.transpose(original, 2).display())
        assertEquals("B♭maj7/D", ChordProgressionParser.transpose(original, -2).display(AccidentalPreference.FLATS))
    }

    @Test fun capoAdvisorFindsAnAllOpenCagedAlternative() {
        val progression = ChordProgressionParser.parse("D A Bm G").chords
        val suggestions = CapoAdvisor.rankSuggestions(progression, allowBarre = false)

        assertEquals(7, suggestions.first().capoFret)
        assertEquals(listOf("G", "D", "Em", "C"), suggestions.first().forms.map { it.playedForm.display() })
        assertTrue(suggestions.first().forms.all { it.usesOpenForm })
    }

    @Test fun capoAdvisorCanOfferBarreDependentAlternativesWhenEnabled() {
        val progression = ChordProgressionParser.parse("F B♭ C").chords

        val withoutBarres = CapoAdvisor.rankSuggestions(progression, allowBarre = false)
        val withBarres = CapoAdvisor.rankSuggestions(progression, allowBarre = true)

        assertTrue(withBarres.isNotEmpty())
        assertTrue(withBarres.any { it.barreFormCount > 0 })
        assertTrue(withoutBarres.all { it.barreFormCount == 0 })
    }
}
