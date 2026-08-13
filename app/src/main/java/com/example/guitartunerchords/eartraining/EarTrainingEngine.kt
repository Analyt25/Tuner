package com.example.guitartunerchords.eartraining

import com.example.guitartunerchords.core.music.MusicalNote
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.Interval
import com.example.guitartunerchords.core.music.InstrumentTunings
import kotlin.math.pow
import kotlin.random.Random

enum class EarTrainingExerciseType { NOTE_IDENTIFICATION, HIGHER_OR_LOWER, MAJOR_OR_MINOR, INTERVAL_IDENTIFICATION, DETUNED_STRING, PLAY_TARGET_NOTE, TUNE_BY_EAR }
enum class EarTrainingDifficulty { BEGINNER, INTERMEDIATE, ADVANCED }
enum class PitchDirection { HIGHER, LOWER, SAME }
enum class TriadQuality { MAJOR, MINOR }
enum class TuningRating { PERFECT, VERY_CLOSE, ACCEPTABLE, ADJUSTMENT_REQUIRED }

sealed interface EarTrainingAnswer {
    data class NoteName(val pitchClass: PitchClass) : EarTrainingAnswer
    data class Direction(val value: PitchDirection) : EarTrainingAnswer
    data class Quality(val value: TriadQuality) : EarTrainingAnswer
    data class IntervalName(val value: Interval) : EarTrainingAnswer
    data class StringNumber(val value: Int) : EarTrainingAnswer
}

data class EarTrainingQuestion(
    val type: EarTrainingExerciseType,
    val notes: List<MusicalNote>,
    val answerOptions: List<EarTrainingAnswer>,
    val correctAnswer: EarTrainingAnswer,
    val playbackFrequenciesHz: List<Double> = notes.map(MusicTheoryService::frequencyFor),
    val targetStringNumber: Int? = null,
    val detuneCents: Int? = null
)

data class EarTrainingSessionState(
    val exerciseType: EarTrainingExerciseType? = null,
    val difficulty: EarTrainingDifficulty = EarTrainingDifficulty.BEGINNER,
    val currentQuestion: EarTrainingQuestion? = null,
    val selectedAnswer: EarTrainingAnswer? = null,
    val score: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val bestScore: Int = 0,
    val answeredQuestions: Int = 0,
    val correctAnswers: Int = 0,
    val isAnswerRevealed: Boolean = false,
    val sessionFinished: Boolean = false,
    val microphoneMatchFrames: Int = 0,
    val tuningRating: TuningRating? = null
)

object EarTrainingEngine {
    fun generate(
        type: EarTrainingExerciseType,
        difficulty: EarTrainingDifficulty,
        random: Random = Random.Default
    ): EarTrainingQuestion = when (type) {
        EarTrainingExerciseType.NOTE_IDENTIFICATION -> noteQuestion(difficulty, random)
        EarTrainingExerciseType.HIGHER_OR_LOWER -> directionQuestion(difficulty, random)
        EarTrainingExerciseType.MAJOR_OR_MINOR -> triadQuestion(difficulty, random)
        EarTrainingExerciseType.INTERVAL_IDENTIFICATION -> intervalQuestion(difficulty, random)
        EarTrainingExerciseType.DETUNED_STRING -> detunedStringQuestion(difficulty, random)
        EarTrainingExerciseType.PLAY_TARGET_NOTE -> targetNoteQuestion(type, difficulty, random)
        EarTrainingExerciseType.TUNE_BY_EAR -> targetNoteQuestion(type, difficulty, random)
    }

    private fun noteQuestion(difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val available = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> naturalPitchClasses
            EarTrainingDifficulty.INTERMEDIATE, EarTrainingDifficulty.ADVANCED -> PitchClass.entries
        }
        val pitchClass = available.random(random)
        val octaveRange = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> 3..4
            EarTrainingDifficulty.INTERMEDIATE -> 3..5
            EarTrainingDifficulty.ADVANCED -> 2..5
        }
        val correct = EarTrainingAnswer.NoteName(pitchClass)
        val options = (available.filterNot { it == pitchClass }.shuffled(random).take(3).map(EarTrainingAnswer::NoteName) + correct)
            .shuffled(random)
        return EarTrainingQuestion(
            EarTrainingExerciseType.NOTE_IDENTIFICATION,
            listOf(MusicalNote(pitchClass, octaveRange.random(random))),
            options,
            correct
        )
    }

    private fun directionQuestion(difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val direction = PitchDirection.entries.random(random)
        val difference = when (direction) {
            PitchDirection.SAME -> 0
            PitchDirection.HIGHER -> when (difficulty) {
                EarTrainingDifficulty.BEGINNER -> random.nextInt(3, 9)
                EarTrainingDifficulty.INTERMEDIATE -> random.nextInt(1, 7)
                EarTrainingDifficulty.ADVANCED -> random.nextInt(1, 3)
            }
            PitchDirection.LOWER -> when (difficulty) {
                EarTrainingDifficulty.BEGINNER -> -random.nextInt(3, 9)
                EarTrainingDifficulty.INTERMEDIATE -> -random.nextInt(1, 7)
                EarTrainingDifficulty.ADVANCED -> -random.nextInt(1, 3)
            }
        }
        val baseMidi = random.nextInt(48, 65)
        val first = MusicTheoryService.noteFromMidi(baseMidi)
        val second = MusicTheoryService.noteFromMidi(baseMidi + difference)
        val options = PitchDirection.entries.map { EarTrainingAnswer.Direction(it) }
        return EarTrainingQuestion(
            EarTrainingExerciseType.HIGHER_OR_LOWER,
            listOf(first, second),
            options,
            EarTrainingAnswer.Direction(direction)
        )
    }

    private fun triadQuestion(difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val quality = TriadQuality.entries.random(random)
        val rootMidi = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> random.nextInt(48, 60)
            EarTrainingDifficulty.INTERMEDIATE -> random.nextInt(45, 65)
            EarTrainingDifficulty.ADVANCED -> random.nextInt(40, 70)
        }
        val third = if (quality == TriadQuality.MAJOR) 4 else 3
        val notes = listOf(rootMidi, rootMidi + third, rootMidi + 7).map(MusicTheoryService::noteFromMidi)
        return EarTrainingQuestion(
            EarTrainingExerciseType.MAJOR_OR_MINOR,
            notes,
            TriadQuality.entries.map { EarTrainingAnswer.Quality(it) },
            EarTrainingAnswer.Quality(quality)
        )
    }

    private fun intervalQuestion(difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val available = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> listOf(Interval.UNISON, Interval.MAJOR_SECOND, Interval.MINOR_THIRD, Interval.MAJOR_THIRD, Interval.PERFECT_FOURTH, Interval.PERFECT_FIFTH, Interval.OCTAVE)
            EarTrainingDifficulty.INTERMEDIATE -> Interval.entries.filter { it != Interval.TRITONE || random.nextBoolean() }
            EarTrainingDifficulty.ADVANCED -> Interval.entries
        }
        val interval = available.random(random)
        val rootMidi = random.nextInt(48, 65)
        return EarTrainingQuestion(
            EarTrainingExerciseType.INTERVAL_IDENTIFICATION,
            listOf(MusicTheoryService.noteFromMidi(rootMidi), MusicTheoryService.noteFromMidi(rootMidi + interval.semitones)),
            available.map { EarTrainingAnswer.IntervalName(it) },
            EarTrainingAnswer.IntervalName(interval)
        )
    }

    private fun detunedStringQuestion(difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val tuning = InstrumentTunings.standardGuitar
        val detunedIndex = random.nextInt(tuning.strings.size)
        val detune = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> listOf(-45, 45).random(random)
            EarTrainingDifficulty.INTERMEDIATE -> listOf(-30, -20, 20, 30).random(random)
            EarTrainingDifficulty.ADVANCED -> listOf(-15, -10, 10, 15).random(random)
        }
        val strings = tuning.strings
        return EarTrainingQuestion(
            EarTrainingExerciseType.DETUNED_STRING,
            strings.map { it.note },
            strings.map { EarTrainingAnswer.StringNumber(it.number) },
            EarTrainingAnswer.StringNumber(strings[detunedIndex].number),
            playbackFrequenciesHz = strings.mapIndexed { index, string ->
                string.targetFrequencyHz * 2.0.pow(if (index == detunedIndex) detune / 1200.0 else 0.0)
            },
            targetStringNumber = strings[detunedIndex].number,
            detuneCents = detune
        )
    }

    private fun targetNoteQuestion(type: EarTrainingExerciseType, difficulty: EarTrainingDifficulty, random: Random): EarTrainingQuestion {
        val strings = InstrumentTunings.standardGuitar.strings
        val candidates = when (difficulty) {
            EarTrainingDifficulty.BEGINNER -> strings.filter { it.note.pitchClass in naturalPitchClasses }
            EarTrainingDifficulty.INTERMEDIATE, EarTrainingDifficulty.ADVANCED -> strings
        }
        val target = candidates.random(random)
        return EarTrainingQuestion(
            type,
            listOf(target.note),
            emptyList(),
            EarTrainingAnswer.NoteName(target.note.pitchClass),
            targetStringNumber = target.number
        )
    }

    private val naturalPitchClasses = listOf(
        PitchClass.C, PitchClass.D, PitchClass.E, PitchClass.F, PitchClass.G, PitchClass.A, PitchClass.B
    )
}

object EarTrainingScoring {
    fun pointsFor(difficulty: EarTrainingDifficulty): Int = when (difficulty) {
        EarTrainingDifficulty.BEGINNER -> 10
        EarTrainingDifficulty.INTERMEDIATE -> 15
        EarTrainingDifficulty.ADVANCED -> 20
    }

    fun isCorrect(question: EarTrainingQuestion, answer: EarTrainingAnswer): Boolean = question.correctAnswer == answer
}
