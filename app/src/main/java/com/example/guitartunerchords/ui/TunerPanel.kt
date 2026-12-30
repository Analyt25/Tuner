package com.example.guitartunerchords.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.data.AppSettings
import com.example.guitartunerchords.data.GuitarHeadstockStyle
import com.example.guitartunerchords.tuner.TunerStatus
import com.example.guitartunerchords.tuner.TunerUiState
import com.example.guitartunerchords.tuner.signalStrength
import com.example.guitartunerchords.ui.instrument.InstrumentHeadstock
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun TunerPanel(
    state: TunerUiState,
    settings: AppSettings,
    onRequestMic: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenPiano: () -> Unit,
    onOpenTraining: () -> Unit,
    onPlay: (GuitarString) -> Unit,
    onAuto: () -> Unit
) {
    val instrument = state.instrumentTuning
    val isVoice = instrument.id == InstrumentTunings.voice.id
    val hasHeadstock = !isVoice && !state.chromaticOnly
    val level = state.signalStrength()
    val inline = state.canChooseHeadstock &&
        settings.guitarHeadstockStyle == GuitarHeadstockStyle.SIX_INLINE
    val colors = MaterialTheme.colorScheme
    val accidental = if (settings.flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val controls: @Composable (Dp, Dp, Boolean) -> Unit = { headerHeight, meterHeight, narrow ->
        val barHeight = minOf(56.dp, headerHeight - 60.dp)
        Row(Modifier.fillMaxWidth().height(barHeight), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (!narrow || state.manualString == null) {
                    Text(stringResource(R.string.tab_tuner), Modifier.weight(1f, fill = false),
                        style = if (narrow) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                        maxLines = 1)
                }
                TunerOptionsIcon(onOpenOptions)
            }
            if (state.manualString != null) {
                FilledTonalButton(onClick = onAuto, modifier = Modifier.testTag("auto_string"),
                    contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Text(stringResource(R.string.auto_detect))
                }
            }
            if (state.microphoneActive && !state.playingReference) InputMeter(level)
            IconButton(onClick = onOpenPiano) {
                Icon(Icons.Outlined.Piano, stringResource(R.string.piano), Modifier.size(28.dp), tint = colors.primary)
            }
            IconButton(onClick = onOpenTraining) {
                Icon(
                    painterResource(R.drawable.ic_ear_training), stringResource(R.string.ear_training),
                    Modifier.size(44.dp), tint = colors.tertiary
                )
            }
        }
        PitchReadout(state, settings, accidental, isVoice, headerHeight - barHeight, onRequestMic)
        key(instrument.id, state.preset, state.capoFret, state.manualString) {
            TuningMeter(state.cents, settings.tolerance, Modifier.height(meterHeight))
        }
    }
    val visual: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                when {
                    isVoice -> VoiceVisualizer(level, state.frequency, Modifier.fillMaxSize())
                    state.chromaticOnly -> ChromaticDial(state.note?.midi, accidental)
                    else -> InstrumentHeadstock(
                        instrument = instrument, strings = state.targetStrings, inline = inline, flats = settings.flats,
                        selectedNumber = state.manualString?.number,
                        detectedNumber = if (state.playingReference) state.manualString?.number
                            else state.target?.takeIf { state.note != null }?.number,
                        level = if (state.playingReference) .66f else level,
                        onPlay = onPlay,
                        modifier = Modifier.fillMaxSize().testTag(if (inline) "headstock_inline" else "headstock_classic")
                    )
                }
            }
            if (!hasHeadstock) {
                Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(if (isVoice) R.string.voice_note_hint else R.string.chromatic_hint),
                        color = colors.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().windowInsetsPadding(
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        ).padding(horizontal = 16.dp), contentAlignment = Alignment.TopCenter
    ) {
        // Keep the entire instrument visible. Scrolling is only needed for very small windows.
        val wide = maxWidth >= 480.dp && maxWidth > maxHeight
        val controlsWidth = if (wide) (maxWidth - 24.dp) / 2 else maxWidth
        val narrow = controlsWidth < 310.dp
        val minInstrumentHeight = when {
            inline -> maxOf(212.dp, minOf((state.targetStrings.size * 48).dp,
                if (wide) maxHeight else maxHeight - 230.dp))
            state.targetStrings.size > 8 -> 252.dp
            else -> 212.dp
        } + if (hasHeadstock) 0.dp else 48.dp
        // Keep 48 dp per inline string where possible, then fit the rows to the available height.
        val controlsSpace = if (wide) maxHeight else maxHeight - minInstrumentHeight
        // Share the newly available height between the readout and the neck on tall phones.
        val headerExtra = if (hasHeadstock && !wide) ((controlsSpace - 290.dp) / 4).coerceIn(0.dp, 48.dp) else 0.dp
        val headerHeight = if (wide) (controlsSpace - 100.dp).coerceIn(108.dp, 140.dp)
            else (controlsSpace - 150.dp).coerceIn(108.dp, 140.dp) + headerExtra
        val meterHeight = if (wide) (controlsSpace - headerHeight).coerceIn(100.dp, 130.dp)
            else (controlsSpace - headerHeight).coerceIn(122.dp, 150.dp)
        val controlsHeight = headerHeight + meterHeight
        val panelHeight = maxOf(maxHeight, if (wide) maxOf(controlsHeight, minInstrumentHeight)
            else controlsHeight + minInstrumentHeight)
        Column(Modifier.widthIn(max = if (wide) 1024.dp else 540.dp).fillMaxWidth()
            .verticalScroll(rememberScrollState())) {
            if (wide) {
                Row(Modifier.height(panelHeight), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Column(Modifier.weight(1f)) { controls(headerHeight, meterHeight, narrow) }
                    visual(Modifier.weight(1f).fillMaxHeight())
                }
            } else {
                Column(Modifier.height(panelHeight)) {
                    controls(headerHeight, meterHeight, narrow)
                    visual(Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }
}

@Composable
internal fun TunerOptionsIcon(onClick: () -> Unit, piano: Boolean = false) {
    IconButton(onClick = onClick) {
        if (piano) {
            Icon(Icons.Outlined.Piano, stringResource(R.string.tuner_options),
                Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
        } else Icon(
            painterResource(R.drawable.ic_tuner_options), stringResource(R.string.tuner_options),
            Modifier.size(44.dp).rotate(45f), tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun InputMeter(level: Float) {
    val label = stringResource(R.string.mic_active)
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.padding(start = 10.dp).size(20.dp, 18.dp).semantics { contentDescription = label }) {
        repeat(5) { index ->
            val x = size.width * (index + .5f) / 5f
            val h = size.height * (.07f + level * (if (index % 2 == 0) .24f else .43f))
            drawLine(color, Offset(x, center.y - h), Offset(x, center.y + h), 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

private fun displayNote(midi: Int, accidental: AccidentalPreference) =
    MusicTheoryService.noteFromMidi(midi).display(accidental)

@Composable
private fun PitchReadout(
    state: TunerUiState,
    settings: AppSettings,
    accidental: AccidentalPreference,
    isVoice: Boolean,
    minHeight: Dp,
    onRequestMic: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val reference = state.manualString?.takeIf { state.playingReference }
    val midi = reference?.midi ?: state.note?.midi
    val cents = state.cents
    val frequency = reference?.frequency(settings.a4) ?: state.frequency
    val tuned = cents != null && abs(cents) <= settings.tolerance
    Box(Modifier.fillMaxWidth().heightIn(min = minHeight), contentAlignment = Alignment.Center) {
        when {
            midi != null && frequency != null -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Text(displayNote(midi, accidental), fontWeight = FontWeight.SemiBold, fontSize = 52.sp,
                        lineHeight = 58.sp, color = if (tuned || reference != null) colors.primary else colors.onSurface,
                        maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (reference != null) {
                                Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, Modifier.size(18.dp), tint = colors.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.reference_tone), Modifier.testTag("reference_playing"),
                                    color = colors.primary, style = MaterialTheme.typography.labelLarge)
                            } else if (cents != null) {
                                val guidance = when {
                                    tuned -> R.string.in_tune_short
                                    cents < 0 -> R.string.raise_pitch
                                    else -> R.string.lower_pitch
                                }
                                Text(stringResource(guidance) + "  ·  " + stringResource(R.string.cents_short, cents.roundToInt()),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (tuned) colors.primary else colors.tertiary)
                            }
                        }
                        Text(stringResource(R.string.frequency_hz, frequency), style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant)
                    }
                }
            }
            state.status == TunerStatus.IDLE || state.status == TunerStatus.ERROR -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (state.status == TunerStatus.ERROR || state.playbackError) {
                        val message = if (state.playbackError) R.string.tone_failed else R.string.mic_error
                        Text(stringResource(message), style = MaterialTheme.typography.bodySmall, color = colors.error)
                    }
                    FilledTonalButton(onClick = onRequestMic) {
                        Icon(Icons.Outlined.Mic, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.turn_on_mic))
                    }
                }
            }
            state.playbackError -> Text(stringResource(R.string.tone_failed), color = colors.error)
            else -> {
                val target = state.manualString
                val prompt = when {
                    isVoice -> stringResource(R.string.sing_note)
                    state.chromaticOnly -> stringResource(R.string.play_note)
                    target != null -> stringResource(R.string.string_target, target.number, displayNote(target.midi, accidental))
                    else -> stringResource(R.string.play_string)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(prompt, style = MaterialTheme.typography.titleLarge)
                    val hint = if (target == null) stringResource(R.string.reference_short, settings.a4.roundToInt())
                        else stringResource(R.string.frequency_hz, target.frequency(settings.a4))
                    Text(hint, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
