package com.example.guitartunerchords.fretboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.piano.CompactPianoKeyboard
import com.example.guitartunerchords.piano.PianoKeyboard
import com.example.guitartunerchords.piano.octaveLabel
import com.example.guitartunerchords.piano.rememberPianoPreview

/** Match by pitch class so a scale crosses C correctly and includes every visible octave. */
internal fun PianoKeyboard.scaleKeys(scale: List<PitchClass>): Set<Int> =
    (first..last).filterTo(mutableSetOf()) { MusicTheoryService.noteFromMidi(it).pitchClass in scale }

@Composable
internal fun PianoScalePanel(
    state: FretboardUiState,
    scale: List<PitchClass>,
    accidental: AccidentalPreference,
    a4: Double,
    header: @Composable () -> Unit,
    choices: @Composable () -> Unit,
    onOctaveChange: (Int) -> Unit,
    onKeyPress: (Int) -> Unit
) {
    val play = rememberPianoPreview(a4)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp)
    ) {
        val sidebar = scaleSidebarWidth()
        val landscape = sidebar > 0.dp
        val keyboardWidth = if (landscape) maxWidth - sidebar - 12.dp else maxWidth
        val wide = keyboardWidth >= 620.dp
        val keyboard = remember(state.pianoOctave, wide) { PianoKeyboard(state.pianoOctave, wide) }
        val marked = remember(keyboard, scale) { keyboard.scaleKeys(scale) }
        val selected = state.selectedPianoMidi?.takeIf { it in keyboard.first..keyboard.last }
        val compact = maxHeight < 310.dp

        val controls: @Composable () -> Unit = {
            header()
            choices()
            ScaleNotes(scale, accidental, selected, compact, state.displayMode == FretboardDisplayMode.ALL_NOTES)
        }
        val summary: @Composable () -> Unit = {
            val text = if (selected == null) {
                stringResource(R.string.fretboard_piano_hint)
            } else {
                val note = MusicTheoryService.noteFromMidi(selected)
                stringResource(
                    R.string.fretboard_piano_note_values,
                    note.display(accidental),
                    MusicTheoryService.degreeLabel(state.root, note.pitchClass),
                    MusicTheoryService.frequencyForMidi(selected, a4),
                    selected
                )
            }
            Box(Modifier.fillMaxWidth().heightIn(min = if (compact) 40.dp else 60.dp), contentAlignment = Alignment.Center) {
                Text(
                    text, modifier = Modifier.testTag("fretboard_summary").semantics { liveRegion = LiveRegionMode.Polite },
                    textAlign = TextAlign.Center,
                    style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        val keys: @Composable (Modifier) -> Unit = { modifier ->
            Column(modifier, verticalArrangement = Arrangement.Center) {
                PianoOctaves(keyboard, selected, onOctaveChange)
                CompactPianoKeyboard(
                    firstMidi = keyboard.first,
                    lastMidi = keyboard.last,
                    marked = marked,
                    root = state.root,
                    flats = accidental == AccidentalPreference.FLATS,
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).height(minOf(300.dp, keyboardWidth * .82f)),
                    selectedMidi = selected,
                    onKeyPress = { midi ->
                        onKeyPress(midi)
                        play(setOf(midi))
                    }
                )
            }
        }
        if (landscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(sidebar).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    controls()
                    if (!compact) summary()
                }
                Column(Modifier.weight(1f).fillMaxHeight().padding(bottom = 6.dp)) {
                    keys(Modifier.weight(1f).fillMaxWidth())
                    // Long scale names may take two lines. Keep the readout clear of the selectors.
                    if (compact) summary()
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                controls()
                keys(Modifier.weight(1f).fillMaxWidth())
                summary()
            }
        }
    }
}

@Composable
private fun ScaleNotes(
    scale: List<PitchClass>,
    accidental: AccidentalPreference,
    selectedMidi: Int?,
    compact: Boolean,
    showAll: Boolean
) {
    val colors = MaterialTheme.colorScheme
    val selectedPitch = selectedMidi?.let { MusicTheoryService.noteFromMidi(it).pitchClass }
    val notes = if (showAll) PitchClass.entries else scale
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(if (compact) 40.dp else 60.dp).testTag("scale_notes"),
        contentAlignment = Alignment.Center
    ) {
        val size = minOf(36.dp, maxWidth / notes.size)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            notes.forEach { pitch ->
                val root = pitch == scale.first()
                val ring = if (pitch == selectedPitch) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier
                val (background, ink) = when {
                    root -> colors.tertiaryContainer to colors.onTertiaryContainer
                    pitch in scale -> colors.primaryContainer to colors.onPrimaryContainer
                    else -> colors.surface to colors.onSurfaceVariant
                }
                Box(
                    Modifier.size(size).then(ring).padding(if (showAll) 1.dp else 3.dp)
                        .background(background, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        pitch.display(accidental), maxLines = 1, color = ink,
                        style = if (size < 28.dp) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun PianoOctaves(keyboard: PianoKeyboard, selected: Int?, onChange: (Int) -> Unit) {
    val octave = keyboard.octave
    val range = keyboard.displayedOctaves(selected)
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onChange(octave - 1) }, enabled = octave > PianoKeyboard.OCTAVES.first) {
            Icon(Icons.Default.ChevronLeft, stringResource(R.string.piano_octave_down))
        }
        val first = stringResource(octaveLabel(range.first))
        Text(
            if (range.first == range.last) first else first + " · " + stringResource(octaveLabel(range.last)),
            Modifier.weight(1f).testTag("piano_octave_title"), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium, maxLines = 2
        )
        IconButton(onClick = { onChange(octave + 1) }, enabled = octave < PianoKeyboard.OCTAVES.last) {
            Icon(Icons.Default.ChevronRight, stringResource(R.string.piano_octave_up))
        }
    }
}
