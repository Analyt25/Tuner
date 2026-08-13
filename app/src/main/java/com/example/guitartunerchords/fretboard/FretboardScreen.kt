@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.fretboard

import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.FretboardNote
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType
import com.example.guitartunerchords.tuner.TunerViewModel

/** A compact scale explorer: select a key, select a scale, then tap a position. */
@Composable
fun FretboardScreen(
    useFlats: Boolean,
    tuner: TunerViewModel,
    onOpenTunerOptions: () -> Unit,
    viewModel: FretboardViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val tunerState by tuner.state.collectAsStateWithLifecycle()
    val accidental = if (useFlats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val notes = remember(state.fretCount, tunerState.instrumentTuning) {
        MusicTheoryService.buildFretboardNotes(tunerState.instrumentTuning, state.fretCount)
    }
    val scale = remember(state.root, state.scaleType) {
        MusicTheoryService.buildScale(state.root, state.scaleType)
    }
    val selected = notes.firstOrNull {
        it.stringNumber == state.selectedStringNumber && it.fret == state.selectedFret
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            TopAppBar(title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.tab_fretboard))
                    IconButton(onClick = onOpenTunerOptions) {
                        Image(
                            painter = painterResource(R.drawable.ic_tuner_options),
                            contentDescription = stringResource(R.string.tuner_options),
                            modifier = Modifier.size(44.dp).rotate(45f),
                            colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            })
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(
                    "${state.root.display(accidental)} ${stringResource(scaleLabel(state.scaleType))}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "${tunerState.instrumentTuning.name} · ${tunerState.targetStrings.joinToString(" ") { it.note }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.fretboard_root), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PitchClass.entries) { pitchClass ->
                        FilterChip(
                            selected = state.root == pitchClass,
                            onClick = { viewModel.selectRoot(pitchClass) },
                            label = { Text(pitchClass.display(accidental)) }
                        )
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.fretboard_scale), style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ScaleType.entries) { scaleType ->
                        FilterChip(
                            selected = state.scaleType == scaleType,
                            onClick = { viewModel.selectScale(scaleType) },
                            label = { Text(stringResource(scaleLabel(scaleType))) }
                        )
                    }
                }
            }
        }
        item {
            LazyRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FretboardDisplayMode.entries) { mode ->
                    FilterChip(
                        selected = state.displayMode == mode,
                        onClick = { viewModel.selectDisplayMode(mode) },
                        label = { Text(stringResource(displayModeLabel(mode))) }
                    )
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                FretboardGrid(
                    notes = notes,
                    root = state.root,
                    scale = scale,
                    displayMode = state.displayMode,
                    accidental = accidental,
                    strings = tunerState.instrumentTuning.strings,
                    selectedStringNumber = state.selectedStringNumber,
                    selectedFret = state.selectedFret,
                    onPositionSelected = viewModel::selectPosition
                )
            }
        }
        selected?.let { note ->
            item { Box(Modifier.padding(horizontal = 16.dp)) { SelectedFretboardNote(note, state.root, accidental) } }
        }
    }
}

@Composable
private fun FretboardGrid(
    notes: List<FretboardNote>,
    root: PitchClass,
    scale: List<PitchClass>,
    displayMode: FretboardDisplayMode,
    accidental: AccidentalPreference,
    strings: List<com.example.guitartunerchords.core.music.InstrumentString>,
    selectedStringNumber: Int?,
    selectedFret: Int?,
    onPositionSelected: (Int, Int) -> Unit
) {
    val fretCount = notes.maxOfOrNull { it.fret } ?: return
    val notesByPosition = remember(notes) { notes.associateBy { it.stringNumber to it.fret } }
    val gridDescription = stringResource(R.string.fretboard_grid_description)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { contentDescription = gridDescription }) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
            Column(Modifier.width(48.dp)) {
                Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.fretboard_string), fontSize = 10.sp, textAlign = TextAlign.Center, maxLines = 1)
                }
                strings.forEach { string ->
                    Box(Modifier.height(48.dp), contentAlignment = Alignment.Center) {
                        Text(string.number.toString(), fontWeight = FontWeight.Bold)
                    }
                }
            }
            (0..fretCount).forEach { fret ->
                Column(Modifier.width(54.dp)) {
                    Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                        Text(
                            if (fret == 0) stringResource(R.string.fretboard_open) else fret.toString(),
                            Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    strings.forEach { string ->
                        val note = notesByPosition.getValue(string.number to fret)
                        FretboardCell(
                            note = note,
                            root = root,
                            isInScale = note.note.pitchClass in scale,
                            visible = displayMode == FretboardDisplayMode.ALL_NOTES || note.note.pitchClass in scale,
                            accidental = accidental,
                            isSelected = note.stringNumber == selectedStringNumber && note.fret == selectedFret,
                            onClick = { onPositionSelected(note.stringNumber, note.fret) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FretboardCell(
    note: FretboardNote,
    root: PitchClass,
    isInScale: Boolean,
    visible: Boolean,
    accidental: AccidentalPreference,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val noteName = note.note.display(accidental)
    val description = stringResource(R.string.fretboard_position_description, noteName, note.stringNumber, note.fret)
    val background = when {
        isSelected -> MaterialTheme.colorScheme.primary
        note.note.pitchClass == root -> MaterialTheme.colorScheme.tertiary
        isInScale -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        note.note.pitchClass == root -> MaterialTheme.colorScheme.onTertiary
        isInScale -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Box(
        Modifier
            .height(48.dp)
            .padding(2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(if (visible || isSelected) background else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (visible) Text(noteName, textAlign = TextAlign.Center, fontSize = 12.sp, color = textColor)
    }
}

@Composable
private fun SelectedFretboardNote(note: FretboardNote, root: PitchClass, accidental: AccidentalPreference) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.fretboard_selected_note), style = MaterialTheme.typography.labelLarge)
            Text(
                stringResource(
                    R.string.fretboard_selected_note_values,
                    note.note.display(accidental),
                    note.stringNumber,
                    note.fret,
                    MusicTheoryService.degreeLabel(root, note.note.pitchClass),
                    note.frequencyHz,
                    note.midi
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun scaleLabel(type: ScaleType): Int = when (type) {
    ScaleType.MAJOR -> R.string.scale_major
    ScaleType.NATURAL_MINOR -> R.string.scale_natural_minor
    ScaleType.HARMONIC_MINOR -> R.string.scale_harmonic_minor
    ScaleType.MELODIC_MINOR -> R.string.scale_melodic_minor
    ScaleType.MAJOR_PENTATONIC -> R.string.scale_major_pentatonic
    ScaleType.MINOR_PENTATONIC -> R.string.scale_minor_pentatonic
    ScaleType.BLUES -> R.string.scale_blues
    ScaleType.DORIAN -> R.string.scale_dorian
    ScaleType.PHRYGIAN -> R.string.scale_phrygian
    ScaleType.LYDIAN -> R.string.scale_lydian
    ScaleType.MIXOLYDIAN -> R.string.scale_mixolydian
    ScaleType.LOCRIAN -> R.string.scale_locrian
}

private fun displayModeLabel(mode: FretboardDisplayMode): Int = when (mode) {
    FretboardDisplayMode.ALL_NOTES -> R.string.fretboard_all_notes
    FretboardDisplayMode.SCALE -> R.string.fretboard_selected_scale
}
