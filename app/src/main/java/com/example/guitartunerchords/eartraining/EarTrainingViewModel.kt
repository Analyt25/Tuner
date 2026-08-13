package com.example.guitartunerchords.eartraining

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.guitartunerchords.core.music.MusicalNote
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class EarTrainingViewModel(application: Application) : AndroidViewModel(application) {
    private val progressRepository = EarTrainingProgressRepository(application)
    private val mutableState = kotlinx.coroutines.flow.MutableStateFlow(EarTrainingSessionState())
    val state: kotlinx.coroutines.flow.StateFlow<EarTrainingSessionState> = mutableState

    fun startExercise(type: EarTrainingExerciseType) {
        val difficulty = mutableState.value.difficulty
        mutableState.value = EarTrainingSessionState(
            exerciseType = type,
            difficulty = difficulty,
            currentQuestion = EarTrainingEngine.generate(type, difficulty)
        )
        viewModelScope.launch {
            val progress = progressRepository.progress(type).first()
            val current = mutableState.value
            if (current.exerciseType == type) {
                mutableState.value = current.copy(bestScore = progress.bestScore, bestStreak = progress.bestStreak)
            }
        }
    }

    fun answer(answer: EarTrainingAnswer) {
        val current = mutableState.value
        val type = current.exerciseType ?: return
        val question = current.currentQuestion ?: return
        if (current.isAnswerRevealed) return
        val correct = EarTrainingScoring.isCorrect(question, answer)
        val nextScore = current.score + if (correct) EarTrainingScoring.pointsFor(current.difficulty) else 0
        val nextStreak = if (correct) current.streak + 1 else 0
        val next = current.copy(
            selectedAnswer = answer,
            score = nextScore,
            streak = nextStreak,
            bestScore = maxOf(current.bestScore, nextScore),
            bestStreak = maxOf(current.bestStreak, nextStreak),
            answeredQuestions = current.answeredQuestions + 1,
            correctAnswers = current.correctAnswers + if (correct) 1 else 0,
            isAnswerRevealed = true
        )
        mutableState.value = next
        viewModelScope.launch {
            progressRepository.recordAnswer(type, next.difficulty, nextScore, nextStreak, correct)
        }
    }

    fun nextQuestion() {
        val current = mutableState.value
        val type = current.exerciseType ?: return
        mutableState.value = current.copy(
            currentQuestion = EarTrainingEngine.generate(type, current.difficulty),
            selectedAnswer = null,
            isAnswerRevealed = false,
            microphoneMatchFrames = 0,
            tuningRating = null
        )
    }

    /** Three matching tuner frames reject transient noise and accidental short notes. */
    fun observeDetectedNote(note: MusicalNote) {
        val current = mutableState.value
        val question = current.currentQuestion ?: return
        if (current.exerciseType != EarTrainingExerciseType.PLAY_TARGET_NOTE || current.isAnswerRevealed) return
        val target = question.notes.first()
        val octaveMatches = current.difficulty != EarTrainingDifficulty.ADVANCED || target.octave == note.octave
        val matches = target.pitchClass == note.pitchClass && octaveMatches
        val frames = if (matches) current.microphoneMatchFrames + 1 else 0
        if (frames < REQUIRED_MATCHING_FRAMES) {
            mutableState.value = current.copy(microphoneMatchFrames = frames)
        } else {
            completeAutomaticResult(correct = true, selectedAnswer = EarTrainingAnswer.NoteName(note.pitchClass))
        }
    }

    fun evaluateTuning(cents: Double?) {
        val current = mutableState.value
        if (current.exerciseType != EarTrainingExerciseType.TUNE_BY_EAR || current.isAnswerRevealed || cents == null) return
        val absolute = kotlin.math.abs(cents)
        val rating = when {
            absolute <= 5.0 -> TuningRating.PERFECT
            absolute <= 12.0 -> TuningRating.VERY_CLOSE
            absolute <= 25.0 -> TuningRating.ACCEPTABLE
            else -> TuningRating.ADJUSTMENT_REQUIRED
        }
        completeAutomaticResult(
            correct = rating != TuningRating.ADJUSTMENT_REQUIRED,
            selectedAnswer = null,
            tuningRating = rating
        )
    }

    fun leaveExercise() {
        mutableState.value = EarTrainingSessionState(difficulty = mutableState.value.difficulty)
    }

    fun frequenciesForCurrentQuestion(): List<Double> = mutableState.value.currentQuestion?.playbackFrequenciesHz
        .orEmpty()

    private fun completeAutomaticResult(correct: Boolean, selectedAnswer: EarTrainingAnswer?, tuningRating: TuningRating? = null) {
        val current = mutableState.value
        val type = current.exerciseType ?: return
        if (current.isAnswerRevealed) return
        val nextScore = current.score + if (correct) EarTrainingScoring.pointsFor(current.difficulty) else 0
        val nextStreak = if (correct) current.streak + 1 else 0
        val next = current.copy(
            selectedAnswer = selectedAnswer,
            score = nextScore,
            streak = nextStreak,
            bestScore = maxOf(current.bestScore, nextScore),
            bestStreak = maxOf(current.bestStreak, nextStreak),
            answeredQuestions = current.answeredQuestions + 1,
            correctAnswers = current.correctAnswers + if (correct) 1 else 0,
            isAnswerRevealed = true,
            microphoneMatchFrames = REQUIRED_MATCHING_FRAMES,
            tuningRating = tuningRating
        )
        mutableState.value = next
        viewModelScope.launch { progressRepository.recordAnswer(type, next.difficulty, nextScore, nextStreak, correct) }
    }

    private companion object { const val REQUIRED_MATCHING_FRAMES = 3 }
}
