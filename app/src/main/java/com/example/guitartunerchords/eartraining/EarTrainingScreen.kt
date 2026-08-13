@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.eartraining

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.tuner.TunerViewModel

@Composable
fun EarTrainingScreen(
    useFlats: Boolean,
    onBack: () -> Unit,
    tuner: TunerViewModel,
    onRequestMic: () -> Unit,
    viewModel: EarTrainingViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (state.exerciseType == null) {
        EarTrainingHome(viewModel::startExercise, onBack)
    } else {
        EarTrainingSession(state, useFlats, tuner, onRequestMic, viewModel::frequenciesForCurrentQuestion, viewModel::answer, viewModel::observeDetectedNote, viewModel::evaluateTuning, viewModel::nextQuestion, viewModel::leaveExercise)
    }
}

@Composable
private fun EarTrainingHome(
    onExerciseSelected: (EarTrainingExerciseType) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TopAppBar(
                title = { Text(stringResource(R.string.ear_training)) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } }
            )
        }
        items(EarTrainingExerciseType.entries) { exercise ->
            Card(modifier = Modifier.fillMaxWidth(), onClick = { onExerciseSelected(exercise) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(exerciseLabel(exercise)), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(stringResource(exerciseDescription(exercise)))
                }
            }
        }
    }
}

@Composable
private fun EarTrainingSession(
    state: EarTrainingSessionState,
    useFlats: Boolean,
    tuner: TunerViewModel,
    onRequestMic: () -> Unit,
    frequencies: () -> List<Double>,
    onAnswer: (EarTrainingAnswer) -> Unit,
    onDetectedNote: (com.example.guitartunerchords.core.music.MusicalNote) -> Unit,
    onEvaluateTuning: (Double?) -> Unit,
    onNext: () -> Unit,
    onLeave: () -> Unit
) {
    val context = LocalContext.current
    val player = remember { AndroidTonePlayer(context) }
    val tunerState by tuner.state.collectAsStateWithLifecycle()
    DisposableEffect(player) { onDispose { player.release(); tuner.stop() } }
    val question = state.currentQuestion ?: return
    val accidental = if (useFlats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val exercise = requireNotNull(state.exerciseType)
    LaunchedEffect(tunerState.frequency, exercise) {
        if (exercise == EarTrainingExerciseType.PLAY_TARGET_NOTE) tunerState.note?.let {
            onDetectedNote(MusicTheoryService.noteFromMidi(it.midi))
        }
    }
    LaunchedEffect(state.isAnswerRevealed) { if (state.isAnswerRevealed) tuner.stop() }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            TopAppBar(
                title = { Text(stringResource(exerciseLabel(exercise))) },
                navigationIcon = { IconButton(onLeave) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } }
            )
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TrainingStat(stringResource(R.string.ear_training_score), state.score)
                TrainingStat(stringResource(R.string.ear_training_streak), state.streak)
                TrainingStat(stringResource(R.string.ear_training_best), state.bestStreak)
            }
            Text(stringResource(exerciseInstruction(exercise)))
        }
        item {
            Button(onClick = { player.play(frequencies()) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.ear_training_play))
            }
        }
        if (question.answerOptions.isNotEmpty()) {
            items(question.answerOptions) { answer ->
                FilterChip(
                    selected = state.selectedAnswer == answer,
                    onClick = { onAnswer(answer) },
                    enabled = !state.isAnswerRevealed,
                    label = { Text(answerLabel(answer, accidental)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (!state.isAnswerRevealed) {
            item {
                MicrophoneExerciseControls(
                    exercise = exercise,
                    question = question,
                    tuner = tuner,
                    tunerState = tunerState,
                    accidental = accidental,
                    onRequestMic = onRequestMic,
                    onEvaluateTuning = onEvaluateTuning
                )
            }
        }
        if (state.isAnswerRevealed) {
            item {
                val correct = when (exercise) {
                    EarTrainingExerciseType.TUNE_BY_EAR -> state.tuningRating != TuningRating.ADJUSTMENT_REQUIRED
                    else -> state.selectedAnswer == question.correctAnswer
                }
                Text(
                    stringResource(if (correct) R.string.ear_training_correct else R.string.ear_training_incorrect),
                    color = if (correct) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium
                )
                if (exercise == EarTrainingExerciseType.DETUNED_STRING) {
                    val targetNote = question.targetStringNumber?.let { number -> question.notes.getOrNull(question.notes.size - number) }?.display(accidental) ?: "—"
                    Text(stringResource(R.string.ear_training_detuned_result, question.targetStringNumber ?: 0, targetNote, question.detuneCents ?: 0))
                }
                else if (exercise == EarTrainingExerciseType.TUNE_BY_EAR) Text(stringResource(R.string.ear_training_tuning_rating, stringResource(tuningRatingLabel(state.tuningRating))))
                else Text(stringResource(R.string.ear_training_answer, answerLabel(question.correctAnswer, accidental)))
                Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.ear_training_next)) }
            }
        }
    }
}

@Composable
private fun MicrophoneExerciseControls(
    exercise: EarTrainingExerciseType,
    question: EarTrainingQuestion,
    tuner: TunerViewModel,
    tunerState: com.example.guitartunerchords.tuner.TunerUiState,
    accidental: AccidentalPreference,
    onRequestMic: () -> Unit,
    onEvaluateTuning: (Double?) -> Unit
) {
    val targetString = TuningPreset.STANDARD.strings.firstOrNull { it.number == question.targetStringNumber }
    Button(
        onClick = {
            if (targetString != null) {
                tuner.preset(TuningPreset.STANDARD)
                tuner.manual(targetString)
            }
            onRequestMic()
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(stringResource(if (exercise == EarTrainingExerciseType.PLAY_TARGET_NOTE) R.string.ear_training_listen_for_note else R.string.ear_training_check_tuner))
    }
    if (exercise == EarTrainingExerciseType.PLAY_TARGET_NOTE) {
        Text(stringResource(R.string.ear_training_target_note, question.notes.first().display(accidental)))
        Text(stringResource(R.string.ear_training_stability, tunerState.note?.name ?: "—"))
    } else {
        Text(stringResource(R.string.ear_training_target_note, question.notes.first().display(accidental)))
        Text(tunerState.note?.let { stringResource(R.string.ear_training_tuner_reading, it.name, tunerState.cents ?: 0.0) } ?: stringResource(R.string.waiting_signal))
        Button(onClick = { onEvaluateTuning(tunerState.cents) }, enabled = tunerState.cents != null, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.ear_training_evaluate_tuning))
        }
    }
}

@Composable
private fun TrainingStat(label: String, value: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun answerLabel(answer: EarTrainingAnswer, accidental: AccidentalPreference): String = when (answer) {
    is EarTrainingAnswer.NoteName -> answer.pitchClass.display(accidental)
    is EarTrainingAnswer.Direction -> stringResource(
        when (answer.value) {
            PitchDirection.HIGHER -> R.string.ear_training_higher
            PitchDirection.LOWER -> R.string.ear_training_lower
            PitchDirection.SAME -> R.string.ear_training_same
        }
    )
    is EarTrainingAnswer.Quality -> stringResource(
        if (answer.value == TriadQuality.MAJOR) R.string.ear_training_major else R.string.ear_training_minor
    )
    is EarTrainingAnswer.IntervalName -> stringResource(intervalLabel(answer.value))
    is EarTrainingAnswer.StringNumber -> stringResource(R.string.ear_training_string_number, answer.value)
}

private fun exerciseLabel(exercise: EarTrainingExerciseType): Int = when (exercise) {
    EarTrainingExerciseType.NOTE_IDENTIFICATION -> R.string.ear_training_note_identification
    EarTrainingExerciseType.HIGHER_OR_LOWER -> R.string.ear_training_higher_or_lower
    EarTrainingExerciseType.MAJOR_OR_MINOR -> R.string.ear_training_major_or_minor
    EarTrainingExerciseType.INTERVAL_IDENTIFICATION -> R.string.ear_training_interval_identification
    EarTrainingExerciseType.DETUNED_STRING -> R.string.ear_training_detuned_string
    EarTrainingExerciseType.PLAY_TARGET_NOTE -> R.string.ear_training_play_target_note
    EarTrainingExerciseType.TUNE_BY_EAR -> R.string.ear_training_tune_by_ear
}

private fun exerciseDescription(exercise: EarTrainingExerciseType): Int = when (exercise) {
    EarTrainingExerciseType.NOTE_IDENTIFICATION -> R.string.ear_training_note_description
    EarTrainingExerciseType.HIGHER_OR_LOWER -> R.string.ear_training_direction_description
    EarTrainingExerciseType.MAJOR_OR_MINOR -> R.string.ear_training_quality_description
    EarTrainingExerciseType.INTERVAL_IDENTIFICATION -> R.string.ear_training_interval_description
    EarTrainingExerciseType.DETUNED_STRING -> R.string.ear_training_detuned_description
    EarTrainingExerciseType.PLAY_TARGET_NOTE -> R.string.ear_training_play_target_description
    EarTrainingExerciseType.TUNE_BY_EAR -> R.string.ear_training_tune_by_ear_description
}

private fun exerciseInstruction(exercise: EarTrainingExerciseType): Int = when (exercise) {
    EarTrainingExerciseType.NOTE_IDENTIFICATION -> R.string.ear_training_note_instruction
    EarTrainingExerciseType.HIGHER_OR_LOWER -> R.string.ear_training_direction_instruction
    EarTrainingExerciseType.MAJOR_OR_MINOR -> R.string.ear_training_quality_instruction
    EarTrainingExerciseType.INTERVAL_IDENTIFICATION -> R.string.ear_training_interval_instruction
    EarTrainingExerciseType.DETUNED_STRING -> R.string.ear_training_detuned_instruction
    EarTrainingExerciseType.PLAY_TARGET_NOTE -> R.string.ear_training_play_target_instruction
    EarTrainingExerciseType.TUNE_BY_EAR -> R.string.ear_training_tune_by_ear_instruction
}

private fun intervalLabel(interval: com.example.guitartunerchords.core.music.Interval): Int = when (interval) {
    com.example.guitartunerchords.core.music.Interval.UNISON -> R.string.interval_unison
    com.example.guitartunerchords.core.music.Interval.MINOR_SECOND -> R.string.interval_minor_second
    com.example.guitartunerchords.core.music.Interval.MAJOR_SECOND -> R.string.interval_major_second
    com.example.guitartunerchords.core.music.Interval.MINOR_THIRD -> R.string.interval_minor_third
    com.example.guitartunerchords.core.music.Interval.MAJOR_THIRD -> R.string.interval_major_third
    com.example.guitartunerchords.core.music.Interval.PERFECT_FOURTH -> R.string.interval_perfect_fourth
    com.example.guitartunerchords.core.music.Interval.TRITONE -> R.string.interval_tritone
    com.example.guitartunerchords.core.music.Interval.PERFECT_FIFTH -> R.string.interval_perfect_fifth
    com.example.guitartunerchords.core.music.Interval.MINOR_SIXTH -> R.string.interval_minor_sixth
    com.example.guitartunerchords.core.music.Interval.MAJOR_SIXTH -> R.string.interval_major_sixth
    com.example.guitartunerchords.core.music.Interval.MINOR_SEVENTH -> R.string.interval_minor_seventh
    com.example.guitartunerchords.core.music.Interval.MAJOR_SEVENTH -> R.string.interval_major_seventh
    com.example.guitartunerchords.core.music.Interval.OCTAVE -> R.string.interval_octave
}

private fun tuningRatingLabel(rating: TuningRating?): Int = when (rating) {
    TuningRating.PERFECT -> R.string.ear_training_perfect
    TuningRating.VERY_CLOSE -> R.string.ear_training_very_close
    TuningRating.ACCEPTABLE -> R.string.ear_training_acceptable
    TuningRating.ADJUSTMENT_REQUIRED, null -> R.string.ear_training_adjustment_required
}
