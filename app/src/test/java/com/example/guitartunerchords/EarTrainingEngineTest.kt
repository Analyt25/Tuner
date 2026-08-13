package com.example.guitartunerchords

import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.eartraining.EarTrainingAnswer
import com.example.guitartunerchords.eartraining.EarTrainingDifficulty
import com.example.guitartunerchords.eartraining.EarTrainingEngine
import com.example.guitartunerchords.eartraining.EarTrainingExerciseType
import com.example.guitartunerchords.eartraining.EarTrainingScoring
import com.example.guitartunerchords.eartraining.PitchDirection
import com.example.guitartunerchords.eartraining.TriadQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class EarTrainingEngineTest {
    @Test fun generatedQuestionsAlwaysContainTheirCorrectAnswer() {
        EarTrainingExerciseType.entries.forEach { type ->
            EarTrainingDifficulty.entries.forEach { difficulty ->
                repeat(25) { index ->
                    val question = EarTrainingEngine.generate(type, difficulty, Random(index))
                    assertEquals(type, question.type)
                    if (question.answerOptions.isNotEmpty()) assertTrue(question.answerOptions.contains(question.correctAnswer))
                    assertTrue(question.notes.isNotEmpty())
                }
            }
        }
    }

    @Test fun beginnerNoteQuestionsUseNaturalPitchClassesOnly() {
        repeat(50) { index ->
            val question = EarTrainingEngine.generate(EarTrainingExerciseType.NOTE_IDENTIFICATION, EarTrainingDifficulty.BEGINNER, Random(index))
            val answer = question.correctAnswer as EarTrainingAnswer.NoteName
            assertTrue(answer.pitchClass in setOf(PitchClass.C, PitchClass.D, PitchClass.E, PitchClass.F, PitchClass.G, PitchClass.A, PitchClass.B))
        }
    }

    @Test fun directionQuestionsMatchTheirPlayedNotes() {
        repeat(100) { index ->
            val question = EarTrainingEngine.generate(EarTrainingExerciseType.HIGHER_OR_LOWER, EarTrainingDifficulty.ADVANCED, Random(index))
            val first = MusicTheoryService.midiFor(question.notes[0])
            val second = MusicTheoryService.midiFor(question.notes[1])
            val direction = (question.correctAnswer as EarTrainingAnswer.Direction).value
            assertEquals(
                when { second > first -> PitchDirection.HIGHER; second < first -> PitchDirection.LOWER; else -> PitchDirection.SAME },
                direction
            )
        }
    }

    @Test fun majorAndMinorQuestionsContainTheExpectedThird() {
        repeat(50) { index ->
            val question = EarTrainingEngine.generate(EarTrainingExerciseType.MAJOR_OR_MINOR, EarTrainingDifficulty.INTERMEDIATE, Random(index))
            val root = MusicTheoryService.midiFor(question.notes[0])
            val third = MusicTheoryService.midiFor(question.notes[1])
            val quality = (question.correctAnswer as EarTrainingAnswer.Quality).value
            assertEquals(if (quality == TriadQuality.MAJOR) 4 else 3, third - root)
        }
    }

    @Test fun scoringIncreasesWithDifficulty() {
        assertEquals(10, EarTrainingScoring.pointsFor(EarTrainingDifficulty.BEGINNER))
        assertEquals(15, EarTrainingScoring.pointsFor(EarTrainingDifficulty.INTERMEDIATE))
        assertEquals(20, EarTrainingScoring.pointsFor(EarTrainingDifficulty.ADVANCED))
    }

    @Test fun detunedStringQuestionHasOnePlayableFrequencyOffset() {
        val question = EarTrainingEngine.generate(EarTrainingExerciseType.DETUNED_STRING, EarTrainingDifficulty.BEGINNER, Random(4))
        val answer = question.correctAnswer as EarTrainingAnswer.StringNumber

        assertEquals(answer.value, question.targetStringNumber)
        assertTrue(question.detuneCents != null && question.detuneCents != 0)
        assertEquals(6, question.playbackFrequenciesHz.size)
    }

    @Test fun microphoneExercisesGenerateStandardGuitarTargets() {
        listOf(EarTrainingExerciseType.PLAY_TARGET_NOTE, EarTrainingExerciseType.TUNE_BY_EAR).forEach { type ->
            val question = EarTrainingEngine.generate(type, EarTrainingDifficulty.INTERMEDIATE, Random(2))
            assertTrue(question.targetStringNumber in 1..6)
            assertTrue(question.answerOptions.isEmpty())
        }
    }
}
