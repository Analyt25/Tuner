package com.example.guitartunerchords.eartraining

import android.content.Context
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.earTrainingStore by preferencesDataStore("ear_training_progress")

data class EarTrainingProgress(
    val bestScore: Int = 0,
    val bestStreak: Int = 0,
    val answeredQuestions: Int = 0,
    val correctAnswers: Int = 0,
    val difficulty: EarTrainingDifficulty = EarTrainingDifficulty.BEGINNER
)

class EarTrainingProgressRepository(private val context: Context) {
    fun progress(type: EarTrainingExerciseType): Flow<EarTrainingProgress> = context.earTrainingStore.data.map { preferences ->
        EarTrainingProgress(
            bestScore = preferences[key(type, "best_score")] ?: 0,
            bestStreak = preferences[key(type, "best_streak")] ?: 0,
            answeredQuestions = preferences[key(type, "answered")] ?: 0,
            correctAnswers = preferences[key(type, "correct")] ?: 0,
            difficulty = EarTrainingDifficulty.entries.getOrElse(preferences[key(type, "difficulty")] ?: 0) { EarTrainingDifficulty.BEGINNER }
        )
    }

    suspend fun recordAnswer(
        type: EarTrainingExerciseType,
        difficulty: EarTrainingDifficulty,
        score: Int,
        streak: Int,
        correct: Boolean
    ) {
        context.earTrainingStore.edit { preferences ->
            val answered = key(type, "answered")
            val correctAnswers = key(type, "correct")
            val bestScore = key(type, "best_score")
            val bestStreak = key(type, "best_streak")
            preferences[answered] = (preferences[answered] ?: 0) + 1
            if (correct) preferences[correctAnswers] = (preferences[correctAnswers] ?: 0) + 1
            preferences[bestScore] = maxOf(preferences[bestScore] ?: 0, score)
            preferences[bestStreak] = maxOf(preferences[bestStreak] ?: 0, streak)
            preferences[key(type, "difficulty")] = difficulty.ordinal
        }
    }

    private fun key(type: EarTrainingExerciseType, value: String) = intPreferencesKey("${type.name.lowercase()}_$value")
}
