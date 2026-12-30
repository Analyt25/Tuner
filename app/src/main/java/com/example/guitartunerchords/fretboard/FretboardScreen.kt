@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.fretboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guitartunerchords.R
import com.example.guitartunerchords.audio.StringTonePlayer
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.FretboardNote
import com.example.guitartunerchords.core.music.InstrumentString
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType
import com.example.guitartunerchords.tuner.TunerUiState
import com.example.guitartunerchords.tuner.TunerViewModel
import com.example.guitartunerchords.ui.TunerOptionsIcon
import com.example.guitartunerchords.ui.instrumentLabel

/** Fret zero sounds the current targets, which already include the capo. */
internal fun TunerUiState.fretboardTuning(a4: Double): InstrumentTuning = instrumentTuning.copy(
    strings = targetStrings.map { string ->
        InstrumentString(string.number, MusicTheoryService.noteFromMidi(string.midi), string.frequency(a4))
    }
)

// Measure after system insets so the instrument keeps enough room beside the controls.
internal fun BoxWithConstraintsScope.scaleSidebarWidth(): Dp =
    if (maxWidth >= 476.dp && maxWidth > maxHeight) (maxWidth * .42f).coerceIn(260.dp, 320.dp) else 0.dp

/** A compact scale explorer: select a key, select a scale, then tap a position. */
@Composable
fun FretboardScreen(
    useFlats: Boolean,
    tuner: TunerViewModel,
    onOpenTunerOptions: () -> Unit,
    piano: Boolean = false,
    viewModel: FretboardViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by tuner.settings.collectAsStateWithLifecycle()
    val accidental = if (useFlats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val scale = remember(state.root, state.scaleType) {
        MusicTheoryService.buildScale(state.root, state.scaleType)
    }
    if (piano) {
        PianoScalePanel(
            state = state, scale = scale, accidental = accidental, a4 = settings.a4,
            header = { FretboardHeader(onOpenTunerOptions, piano, stringResource(R.string.piano)) },
            choices = { FretboardControls(state, accidental, viewModel) },
            onOctaveChange = viewModel::selectPianoOctave,
            onKeyPress = viewModel::selectPianoNote
        )
        return
    }
    val tunerState by tuner.state.collectAsStateWithLifecycle()
    val tuning = remember(tunerState.instrumentTuning, tunerState.targetStrings, settings.a4) {
        tunerState.fretboardTuning(settings.a4)
    }
    val notes = remember(state.fretCount, tuning, settings.a4) {
        MusicTheoryService.buildFretboardNotes(tuning, state.fretCount, settings.a4)
    }
    val scope = rememberCoroutineScope()
    val player = remember(scope) { StringTonePlayer(scope) }
    var playbackFailed by remember(tuning) { mutableStateOf(false) }
    DisposableEffect(tuning) { onDispose { player.stop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { player.stop() }
    val selected = notes.firstOrNull {
        it.stringNumber == state.selectedStringNumber && it.fret == state.selectedFret
    }

    val playPosition: (Int, Int) -> Unit = { stringNumber, fret ->
        viewModel.selectPosition(stringNumber, fret)
        val position = notes.first { it.stringNumber == stringNumber && it.fret == fret }
        playbackFailed = false
        player.play(position.frequencyHz, tuning) { playbackFailed = !it }
    }
    val capo = if (tunerState.capoFret > 0) " · " + stringResource(R.string.capo_fret, tunerState.capoFret) else ""
    val header: @Composable () -> Unit = {
        FretboardHeader(
            onOpenTunerOptions, piano,
            instrument = if (tuning.strings.isEmpty()) null else instrumentLabel(tuning) + capo,
            strings = tuning.stringsInPhysicalOrder().joinToString("  ") { it.note.display(accidental) }
        )
    }
    val summary: @Composable (Boolean) -> Unit = { compact ->
        Text(
            if (playbackFailed) stringResource(R.string.tone_failed)
            else if (selected == null) stringResource(R.string.fretboard_hint)
            else stringResource(
                R.string.fretboard_selected_note_values,
                selected.note.display(accidental), selected.stringNumber, selected.fret,
                MusicTheoryService.degreeLabel(state.root, selected.note.pitchClass),
                selected.frequencyHz, selected.midi
            ),
            modifier = Modifier.fillMaxWidth().testTag("fretboard_summary")
                .semantics { liveRegion = LiveRegionMode.Polite },
            textAlign = TextAlign.Center,
            style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = if (playbackFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp)
    ) {
        val showInstrument = maxHeight > 280.dp
        val sidebarWidth = scaleSidebarWidth()
        if (tuning.strings.isEmpty()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                header()
                Column(Modifier.weight(1f).padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)
                ) {
                    if (showInstrument) {
                        Icon(Icons.Outlined.MusicNote, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(instrumentLabel(tuning), style = MaterialTheme.typography.titleLarge)
                    }
                    Text(stringResource(R.string.fretboard_no_strings), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onOpenTunerOptions) { Text(stringResource(R.string.fretboard_choose_instrument)) }
                }
            }
        } else if (sidebarWidth > 0.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(sidebarWidth).fillMaxHeight(),
                    verticalArrangement = Arrangement.Center) {
                    header()
                    FretboardControls(state, accidental, viewModel)
                    Box(Modifier.weight(1f, fill = false).padding(vertical = 4.dp)) { summary(!showInstrument) }
                }
                FretboardGrid(notes, state, scale, accidental, Modifier.weight(1f).fillMaxHeight(), playPosition)
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                header()
                FretboardControls(state, accidental, viewModel)
                FretboardGrid(notes, state, scale, accidental, Modifier.weight(1f).fillMaxWidth(), playPosition)
                Box(Modifier.padding(vertical = 8.dp)) { summary(false) }
            }
        }
    }
}

@Composable
private fun FretboardHeader(
    onOpenTunerOptions: () -> Unit,
    piano: Boolean,
    instrument: String?,
    strings: String = ""
) {
    Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.tab_fretboard), style = MaterialTheme.typography.titleLarge)
        TunerOptionsIcon(onOpenTunerOptions, piano = piano)
        if (instrument != null) {
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(instrument, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (strings.isNotEmpty()) {
                    Text(
                        strings, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ScaleChoices(
    state: FretboardUiState,
    accidental: AccidentalPreference,
    viewModel: FretboardViewModel
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FretboardChoice(
            label = stringResource(R.string.fretboard_root),
            choices = PitchClass.entries,
            current = state.root,
            onSelected = viewModel::selectRoot,
            modifier = Modifier.weight(1f).testTag("roots"),
            optionsTag = "root_options"
        ) { it.display(accidental) }
        FretboardChoice(
            label = stringResource(R.string.fretboard_scale),
            choices = ScaleType.entries,
            current = state.scaleType,
            onSelected = viewModel::selectScale,
            modifier = Modifier.weight(2.2f).testTag("scales"),
            optionsTag = "scale_options"
        ) { stringResource(scaleLabel(it)) }
    }
}

@Composable
private fun FretboardControls(
    state: FretboardUiState,
    accidental: AccidentalPreference,
    viewModel: FretboardViewModel
) {
    ScaleChoices(state, accidental, viewModel)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        val modes = FretboardDisplayMode.entries
        modes.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = state.displayMode == mode,
                onClick = { viewModel.selectDisplayMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                icon = {}
            ) {
                Text(stringResource(displayModeLabel(mode)), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun <T> FretboardChoice(
    label: String,
    choices: List<T>,
    current: T,
    onSelected: (T) -> Unit,
    modifier: Modifier,
    optionsTag: String,
    optionLabel: @Composable (T) -> String
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.heightIn(min = 52.dp),
        onClick = { expanded = true },
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = colors.primary, maxLines = 1)
                Text(optionLabel(current), style = MaterialTheme.typography.labelLarge, maxLines = 2,
                    overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp), tint = colors.primary)
        }
    }
    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            title = { Text(label) },
            text = {
                LazyColumn(Modifier.testTag(optionsTag)) {
                    items(choices) { option ->
                        val chosen = option == current
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                .background(if (chosen) colors.primaryContainer else Color.Transparent)
                                .selectable(chosen, role = Role.RadioButton, onClick = {
                                    onSelected(option)
                                    expanded = false
                                })
                                .heightIn(min = 48.dp).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(optionLabel(option), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                                color = if (chosen) colors.onPrimaryContainer else colors.onSurface)
                            if (chosen) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { expanded = false }) { Text(stringResource(R.string.close)) }
            }
        )
    }
}

@Composable
private fun FretboardGrid(
    notes: List<FretboardNote>,
    state: FretboardUiState,
    scale: List<PitchClass>,
    accidental: AccidentalPreference,
    modifier: Modifier,
    onPositionSelected: (Int, Int) -> Unit
) {
    // Tablature reads from string 1 at the top, even in re-entrant tunings.
    val frets = remember(notes) {
        notes.groupBy { it.fret }.mapValues { (_, column) -> column.sortedBy { it.stringNumber } }
    }
    val open = frets.getValue(0)
    // Divide the available pixels, avoiding a rounding error that can clip the last string.
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val density = LocalDensity.current
        val compact = maxHeight < 280.dp
        val header = if (compact) 24.dp else 30.dp
        val inset = if (compact) 2.dp else 6.dp
        val cellHeight = with(density) {
            val available = constraints.maxHeight - header.roundToPx() - 2 * inset.roundToPx()
            (available / open.size).coerceIn(1, 68.dp.roundToPx()).toDp()
        }
        val openWidth = minOf(80.dp, maxWidth * .25f)
        val widthForFrets = maxWidth - openWidth
        val visibleFrets = (widthForFrets / 46.dp).toInt().coerceIn(1, state.fretCount)
        val cellWidth = widthForFrets / visibleFrets
        val description = stringResource(R.string.fretboard_grid_description)
        Surface(
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = description },
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Row(Modifier.padding(vertical = inset)) {
                Column(Modifier.width(openWidth)) {
                    Box(Modifier.fillMaxWidth().height(header), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.fretboard_open),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    open.forEach { note ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(cellHeight)) {
                            Text(
                                note.stringNumber.toString(),
                                Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FretboardCell(note, state, scale, accidental, minOf(openWidth * .68f, cellWidth),
                                cellHeight, onPositionSelected)
                        }
                    }
                }
                LazyRow(modifier = Modifier.weight(1f)) {
                    items(state.fretCount) { index ->
                        val fret = index + 1
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FretNumber(fret, cellWidth, header)
                            frets.getValue(fret).forEach { note ->
                                FretboardCell(note, state, scale, accidental, cellWidth, cellHeight, onPositionSelected)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FretNumber(fret: Int, width: Dp, height: Dp) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        Modifier.size(width, height).drawBehind {
            val y = size.height - 4.dp.toPx()
            val radius = 1.8.dp.toPx()
            when (fret % 12) {
                3, 5, 7, 9 -> drawCircle(ink, radius, Offset(center.x, y))
                0 -> {
                    drawCircle(ink, radius, Offset(center.x - 4.dp.toPx(), y))
                    drawCircle(ink, radius, Offset(center.x + 4.dp.toPx(), y))
                }
            }
        },
        contentAlignment = Alignment.Center
    ) {
        Text(fret.toString(), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelMedium, color = ink)
    }
}

@Composable
private fun FretboardCell(
    note: FretboardNote,
    state: FretboardUiState,
    scale: List<PitchClass>,
    accidental: AccidentalPreference,
    width: Dp,
    height: Dp,
    onPositionSelected: (Int, Int) -> Unit
) {
    val palette = MaterialTheme.colorScheme
    val isSelected = note.stringNumber == state.selectedStringNumber && note.fret == state.selectedFret
    val isOpen = note.fret == 0
    val isRoot = note.note.pitchClass == state.root
    val inScale = note.note.pitchClass in scale
    val noteName = note.note.display(accidental)
    val description = stringResource(R.string.fretboard_position_description, noteName, note.stringNumber, note.fret)
    Box(
        modifier = Modifier.size(width, height)
            .drawBehind {
                if (!isOpen) {
                    val thickness = (0.9f + 0.24f * (note.stringNumber - 1)).coerceAtMost(2.6f).dp
                    drawLine(
                        palette.outline.copy(alpha = 0.6f),
                        Offset(0f, center.y), Offset(size.width, center.y), thickness.toPx()
                    )
                }
                val edge = if (isOpen) 3.dp.toPx() else 1.dp.toPx()
                val x = size.width - edge / 2f
                drawLine(if (isOpen) palette.outline else palette.outlineVariant, Offset(x, 0f), Offset(x, size.height), edge)
            }
            .clickable(role = Role.Button) { onPositionSelected(note.stringNumber, note.fret) }
            .semantics { contentDescription = description; selected = isSelected },
        contentAlignment = Alignment.Center
    ) {
        // The open pitches stay readable even if the current scale excludes them.
        if (isOpen || inScale || isSelected || state.displayMode == FretboardDisplayMode.ALL_NOTES) {
            val background = when {
                isRoot -> palette.primary
                inScale -> palette.primaryContainer
                else -> palette.surfaceContainerHighest
            }
            val ink = when {
                isRoot -> palette.onPrimary
                inScale -> palette.onPrimaryContainer
                else -> palette.onSurfaceVariant
            }
            val ring = if (isSelected) Modifier.border(2.dp, palette.primary, CircleShape) else Modifier
            val badgeHeight = (height - 2.dp).coerceIn(1.dp, 42.dp)
            val badgeWidth = minOf(width - 3.dp, 42.dp)
            val textSize = with(LocalDensity.current) { minOf(13.sp.toDp(), badgeHeight * .54f, badgeWidth / 2.8f).toSp() }
            Box(
                Modifier.size(badgeWidth, badgeHeight).then(ring).padding(2.dp).background(background, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    noteName, color = ink, style = MaterialTheme.typography.labelMedium,
                    fontSize = textSize, lineHeight = textSize * 1.15f,
                    fontWeight = if (isRoot || isOpen) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1
                )
            }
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
