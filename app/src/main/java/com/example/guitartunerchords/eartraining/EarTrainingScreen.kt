@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.eartraining

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Piano
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.MusicalNote
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.tuner.TunerStatus
import com.example.guitartunerchords.tuner.TunerUiState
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
    BackHandler { if (state.exerciseType == null) onBack() else viewModel.leaveExercise() }
    if (state.exerciseType == null) {
        EarTrainingHome(viewModel::startExercise, onBack)
    } else {
        EarTrainingSession(
            state, useFlats, tuner, onRequestMic, viewModel::answer,
            viewModel::observeDetectedNote, viewModel::evaluateTuning,
            viewModel::nextQuestion, viewModel::leaveExercise
        )
    }
}

@Composable
private fun TrainingBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

@Composable
private fun EarTrainingHome(
    onExerciseSelected: (EarTrainingExerciseType) -> Unit,
    onBack: () -> Unit
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { TrainingBar(stringResource(R.string.ear_training), onBack) }
        EarTrainingExerciseType.entries.groupBy { it.needsMicrophone }.forEach { (needsMicrophone, exercises) ->
            item {
                Text(
                    stringResource(if (needsMicrophone) R.string.training_with_mic else R.string.training_listening),
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(exercises) { exercise ->
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onExerciseSelected(exercise) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = exerciseIcon(exercise),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            .padding(11.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(exerciseLabel(exercise)), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(exerciseDescription(exercise)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Outlined.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private val EarTrainingExerciseType.needsMicrophone: Boolean
    get() = this == EarTrainingExerciseType.PLAY_TARGET_NOTE || this == EarTrainingExerciseType.TUNE_BY_EAR

private fun exerciseIcon(exercise: EarTrainingExerciseType) = when (exercise) {
    EarTrainingExerciseType.NOTE_IDENTIFICATION -> Icons.Outlined.MusicNote
    EarTrainingExerciseType.HIGHER_OR_LOWER -> Icons.Outlined.SwapVert
    EarTrainingExerciseType.MAJOR_OR_MINOR -> Icons.Outlined.Piano
    EarTrainingExerciseType.INTERVAL_IDENTIFICATION -> Icons.Outlined.UnfoldMore
    EarTrainingExerciseType.DETUNED_STRING -> Icons.Outlined.GraphicEq
    EarTrainingExerciseType.PLAY_TARGET_NOTE -> Icons.Outlined.Mic
    EarTrainingExerciseType.TUNE_BY_EAR -> Icons.Outlined.Tune
}

@Composable
private fun EarTrainingSession(
    state: EarTrainingSessionState,
    useFlats: Boolean,
    tuner: TunerViewModel,
    onRequestMic: () -> Unit,
    onAnswer: (EarTrainingAnswer) -> Unit,
    onDetectedNote: (MusicalNote) -> Unit,
    onEvaluateTuning: (Double?) -> Unit,
    onNext: () -> Unit,
    onLeave: () -> Unit
) {
    val question = state.currentQuestion ?: return
    val exercise = question.type
    val accidental = if (useFlats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val context = LocalContext.current
    val player = remember { AndroidTonePlayer(context) }
    val tunerState by tuner.state.collectAsStateWithLifecycle()
    val settings by tuner.settings.collectAsStateWithLifecycle()
    DisposableEffect(player, tuner) {
        val originalString = tuner.state.value.manualString
        onDispose {
            player.release()
            tuner.stop()
            if (tuner.state.value.manualString != originalString) tuner.manual(originalString)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }
    LaunchedEffect(tunerState, exercise) {
        if (exercise == EarTrainingExerciseType.PLAY_TARGET_NOTE && tunerState.microphoneActive) {
            tunerState.note?.let { onDetectedNote(MusicTheoryService.noteFromMidi(it.midi)) }
        }
    }
    val list = rememberLazyListState()
    LaunchedEffect(state.isAnswerRevealed) {
        if (state.isAnswerRevealed) {
            tuner.stop()
            player.stop()
            list.animateScrollToItem(2)
        } else if (list.firstVisibleItemIndex > 0) {
            list.scrollToItem(0)
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        state = list,
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { TrainingBar(stringResource(exerciseLabel(exercise)), onLeave) }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                TrainingStat(stringResource(R.string.ear_training_score), state.score, Modifier.weight(1f))
                TrainingStat(stringResource(R.string.ear_training_streak), state.streak, Modifier.weight(1f))
                TrainingStat(stringResource(R.string.ear_training_best), state.bestStreak, Modifier.weight(1f))
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(exerciseInstruction(exercise)), style = MaterialTheme.typography.bodyLarge)
                    Button(
                        onClick = {
                            // Reference tones must match the calibrated tuner and never count as a played answer.
                            if (exercise.needsMicrophone) tuner.stop()
                            val calibration = settings.a4 / MusicTheoryService.DEFAULT_A4_HZ
                            player.play(question.playbackFrequenciesHz.map { it * calibration })
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null)
                        Text(stringResource(R.string.ear_training_play), Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        if (state.isAnswerRevealed) {
            item {
                TrainingResult(state, question, accidental) {
                    player.stop()
                    onNext()
                }
            }
        } else if (exercise.needsMicrophone) {
            item {
                MicrophoneExerciseControls(
                    question, tuner, tunerState, accidental,
                    onRequestMic = {
                        player.stop()
                        onRequestMic()
                    },
                    onEvaluateTuning = onEvaluateTuning
                )
            }
        }
        if (question.answerOptions.isNotEmpty()) {
            item {
                AnswerChoices(question, state, accidental, onAnswer)
            }
        }
    }
}

@Composable
private fun AnswerChoices(
    question: EarTrainingQuestion,
    state: EarTrainingSessionState,
    accidental: AccidentalPreference,
    onAnswer: (EarTrainingAnswer) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val columns = if (question.type == EarTrainingExerciseType.HIGHER_OR_LOWER) 1 else 2
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        question.answerOptions.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { answer ->
                    val correct = state.isAnswerRevealed && answer == question.correctAnswer
                    val wrong = state.isAnswerRevealed && answer == state.selectedAnswer && !correct
                    Surface(
                        onClick = { onAnswer(answer) },
                        enabled = !state.isAnswerRevealed,
                        modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = when {
                            correct -> colors.primaryContainer
                            wrong -> colors.errorContainer
                            else -> colors.surfaceContainerHigh
                        },
                        contentColor = when {
                            correct -> colors.onPrimaryContainer
                            wrong -> colors.onErrorContainer
                            else -> colors.onSurface
                        }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (correct || wrong) {
                                Icon(if (correct) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, null, Modifier.size(18.dp))
                            }
                            Text(
                                answerLabel(answer, accidental),
                                textAlign = TextAlign.Center,
                                style = if (answer is EarTrainingAnswer.NoteName) MaterialTheme.typography.titleLarge
                                else MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingResult(
    state: EarTrainingSessionState,
    question: EarTrainingQuestion,
    accidental: AccidentalPreference,
    onNext: () -> Unit
) {
    val correct = if (question.type == EarTrainingExerciseType.TUNE_BY_EAR) {
        state.tuningRating != TuningRating.ADJUSTMENT_REQUIRED
    } else state.selectedAnswer == question.correctAnswer
    val result = when (question.type) {
        EarTrainingExerciseType.DETUNED_STRING -> {
            val position = question.answerOptions.indexOf(question.correctAnswer)
            val target = question.notes.getOrNull(position)?.display(accidental) ?: "—"
            stringResource(R.string.ear_training_detuned_result, question.targetStringNumber ?: 0, target, question.detuneCents ?: 0)
        }
        EarTrainingExerciseType.TUNE_BY_EAR ->
            stringResource(R.string.ear_training_tuning_rating, stringResource(tuningRatingLabel(state.tuningRating)))
        else -> stringResource(R.string.ear_training_answer, answerLabel(question.correctAnswer, accidental))
    }
    Column(
        Modifier.padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            stringResource(if (correct) R.string.ear_training_correct else R.string.ear_training_incorrect),
            color = if (correct) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.titleMedium
        )
        Text(result, style = MaterialTheme.typography.bodyMedium)
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.ear_training_next))
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun MicrophoneExerciseControls(
    question: EarTrainingQuestion,
    tuner: TunerViewModel,
    tunerState: TunerUiState,
    accidental: AccidentalPreference,
    onRequestMic: () -> Unit,
    onEvaluateTuning: (Double?) -> Unit
) {
    val playingNote = question.type == EarTrainingExerciseType.PLAY_TARGET_NOTE
    val targetString = TuningPreset.STANDARD.strings.firstOrNull { it.number == question.targetStringNumber }
    val active = tunerState.microphoneActive
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val targetNote = question.notes.first().display(accidental)
        Text(
            if (targetString == null) stringResource(R.string.ear_training_target_note, targetNote)
            else stringResource(R.string.string_target, targetString.number, targetNote),
            style = MaterialTheme.typography.titleMedium
        )
        OutlinedButton(
            onClick = {
                if (active) tuner.stop() else {
                    if (targetString != null) tuner.manual(targetString)
                    onRequestMic()
                }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Icon(if (active) Icons.Outlined.Stop else Icons.Outlined.Mic, null)
            val label = when {
                active -> R.string.stop
                playingNote -> R.string.ear_training_listen_for_note
                else -> R.string.ear_training_check_tuner
            }
            Text(stringResource(label), Modifier.padding(start = 8.dp))
        }
        if (tunerState.status == TunerStatus.ERROR) {
            Text(stringResource(R.string.mic_error), color = MaterialTheme.colorScheme.error)
        } else if (active) {
            val detected = tunerState.note?.name
            val reading = when {
                detected == null -> stringResource(R.string.waiting_signal)
                playingNote -> stringResource(R.string.ear_training_stability, detected)
                else -> stringResource(R.string.ear_training_tuner_reading, detected, tunerState.cents ?: 0.0)
            }
            Text(reading, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!playingNote) {
                Button(
                    onClick = { onEvaluateTuning(tunerState.cents) },
                    enabled = tunerState.cents != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.ear_training_evaluate_tuning))
                }
            }
        }
    }
}

@Composable
private fun TrainingStat(label: String, value: Int, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
