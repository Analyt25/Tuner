@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.chords

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.piano.CompactPianoKeyboard
import com.example.guitartunerchords.piano.rememberPianoPreview
import com.example.guitartunerchords.ui.TunerOptionsIcon

private val pitches = PitchClass.entries.associateBy { it.display(AccidentalPreference.SHARPS).replace('♯', '#') }
private fun preference(flats: Boolean) = if (flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
private fun String.noteName(flats: Boolean) = pitches[this]?.display(preference(flats)) ?: this
private fun Chord.name(flats: Boolean) = root.noteName(flats) + suffix
private fun Chord.noteList(flats: Boolean) = notes.joinToString(" · ") { it.noteName(flats) }
private fun GuitarString.label(flats: Boolean) = MusicTheoryService.noteFromMidi(midi).display(preference(flats))

private enum class ChordSort { ROOT, TYPE }

@Composable
internal fun ChordsScreen(
    chords: List<Chord>,
    favoriteIds: Set<String>,
    recentIds: List<String>,
    flats: Boolean,
    instrumentName: String,
    strings: List<GuitarString>,
    useCatalogShapes: Boolean,
    toggleFavorite: (String) -> Unit,
    select: (Chord) -> Unit,
    clearHistory: () -> Unit,
    onOpenTunerOptions: () -> Unit,
    piano: Boolean = false
) {
    var query by rememberSaveable { mutableStateOf("") }
    var root by rememberSaveable { mutableStateOf<String?>(null) }
    var sort by rememberSaveable { mutableStateOf(ChordSort.ROOT) }
    var showingFavorites by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val recent = remember(chords, recentIds, query, root) {
        if (query.isBlank() && root == null) {
            recentIds.distinct().mapNotNull { id -> chords.find { it.id == id } }
        } else emptyList()
    }
    val filtered = remember(chords, query, root, sort, recent) {
        val search = query.trim().replace('♯', '#').replace('♭', 'b')
        // A single note should match a chord tone, never a suffix (A in maj7) or a flat sign (B in Db).
        val note = chordSearchPitch(search)
        fun matches(text: String) = text.replace('♭', 'b').contains(search, ignoreCase = true)
        val order = when (sort) {
            ChordSort.ROOT -> compareBy<Chord> { pitches[it.root] }.thenBy { it.suffix }
            ChordSort.TYPE -> compareBy<Chord> { it.suffix }.thenBy { pitches[it.root] }
        }
        chords.filter { chord ->
            chord !in recent && (root == null || root == chord.root) && when {
                search.isEmpty() -> true
                note != null -> chord.notes.any { pitches[it] == note }
                else -> matches(chord.displayName) || matches(chord.name(true)) || chord.aliases.any(::matches)
            }
        }.sortedWith(order)
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.tab_chords), style = MaterialTheme.typography.titleLarge) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.background),
            actions = {
                TunerOptionsIcon(onOpenTunerOptions, piano = piano)
                IconButton(onClick = { showingFavorites = true }) {
                    Icon(Icons.Outlined.FavoriteBorder, stringResource(R.string.tab_favorites))
                }
            }
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item(key = "search") {
                ChordSearch(query, { query = it }, sort) { sort = it }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = root == null,
                            onClick = { root = null },
                            label = { Text(stringResource(R.string.chord_all_roots)) },
                            shape = CircleShape
                        )
                    }
                    items(pitches.keys.toList()) { pitch ->
                        FilterChip(
                            selected = root == pitch,
                            onClick = { root = if (root == pitch) null else pitch },
                            label = { Text(pitch.noteName(flats)) },
                            shape = CircleShape
                        )
                    }
                }
                Text(
                    text = when {
                        piano -> stringResource(R.string.piano)
                        strings.isEmpty() -> instrumentName
                        else -> "$instrumentName  ·  " + strings.joinToString("  ") { it.label(flats) }
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
                HorizontalDivider(color = colors.outlineVariant)
            }
            if (recent.isNotEmpty()) {
                item(key = "recent") {
                    Row(Modifier.padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.recent_chords), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleSmall
                        )
                        TextButton(onClick = clearHistory) { Text(stringResource(R.string.clear)) }
                    }
                }
                items(recent, key = { "recent-${it.id}" }) { chord ->
                    ChordRow(chord, flats, piano, chord.id in favoriteIds, toggleFavorite, select)
                }
                item(key = "catalog") {
                    Text(
                        stringResource(R.string.chord_catalog), Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
            if (filtered.isEmpty() && recent.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.no_chords), color = colors.onSurfaceVariant)
                    }
                }
            }
            items(filtered, key = { it.id }) { chord ->
                ChordRow(chord, flats, piano, chord.id in favoriteIds, toggleFavorite) {
                    focus.clearFocus()
                    select(it)
                }
            }
        }
    }
    if (showingFavorites) {
        FavoriteChordsDialog(
            chords.filter { it.id in favoriteIds }, flats, piano, toggleFavorite,
            onSelect = {
                showingFavorites = false
                select(it)
            },
            onDismiss = { showingFavorites = false }
        )
    }
}

@Composable
private fun ChordSearch(query: String, onChange: (String) -> Unit, sort: ChordSort, onSort: (ChordSort) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TextField(
            value = query,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            placeholder = {
                Text(
                    stringResource(R.string.search_chords), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            shape = RoundedCornerShape(18.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHigh,
                unfocusedContainerColor = colors.surfaceContainer,
                unfocusedIndicatorColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent
            ),
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) } }
            } else null
        )
        Box {
            IconButton(onClick = { expanded = true }) {
                Icon(
                    Icons.Outlined.SwapVert, stringResource(R.string.chord_sort),
                    tint = if (sort == ChordSort.TYPE) colors.primary else colors.onSurfaceVariant
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                ChordSort.entries.forEach { choice ->
                    DropdownMenuItem(
                        text = { Text(stringResource(if (choice == ChordSort.ROOT) R.string.sort_root else R.string.sort_type)) },
                        trailingIcon = {
                            if (sort == choice) Icon(Icons.Outlined.Check, null, tint = colors.primary)
                        },
                        onClick = {
                            onSort(choice)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChordRow(
    chord: Chord, flats: Boolean, piano: Boolean, favorite: Boolean,
    toggleFavorite: (String) -> Unit, select: (Chord) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val notes = remember(chord, flats, piano) {
        if (piano) ChordCatalog.pianoTones(chord, flats).joinToString(" · ") { it.name }
        else chord.noteList(flats)
    }
    Row(
        Modifier.fillMaxWidth().testTag("chord_${chord.id}").clickable { select(chord) }
            .padding(start = 16.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            chord.name(flats), Modifier.widthIn(min = 88.dp).padding(end = 8.dp),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold
        )
        Text(
            notes, Modifier.weight(1f),
            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
        )
        IconButton(onClick = { toggleFavorite(chord.id) }) {
            Icon(
                if (favorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite),
                tint = if (favorite) colors.primary else colors.outline
            )
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant.copy(alpha = .55f))
}

@Composable
private fun FavoriteChordsDialog(
    chords: List<Chord>,
    flats: Boolean,
    piano: Boolean,
    toggleFavorite: (String) -> Unit,
    onSelect: (Chord) -> Unit,
    onDismiss: () -> Unit
) {
    ChordSheet(stringResource(R.string.tab_favorites), onDismiss) {
        if (chords.isEmpty()) {
            Text(
                stringResource(R.string.no_favorites),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(Modifier.heightIn(max = 420.dp)) {
                items(chords, key = { it.id }) { chord ->
                    ChordRow(chord, flats, piano, true, toggleFavorite, onSelect)
                }
            }
        }
    }
}

@Composable
private fun ChordSheet(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Row(
                    Modifier.padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, stringResource(R.string.close)) }
                }
                content()
            }
        }
    }
}

@Composable
internal fun ChordDialog(
    chord: Chord,
    leftHanded: Boolean,
    flats: Boolean,
    instrumentName: String,
    strings: List<GuitarString>,
    useCatalogShapes: Boolean,
    piano: Boolean = false,
    a4: Double = 440.0,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ChordSheet(chord.name(flats), onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (piano) {
                PianoChordContent(chord, flats, a4)
                return@Column
            }
            val positions = remember(chord, strings, useCatalogShapes) {
                when {
                    strings.isEmpty() -> emptyList()
                    useCatalogShapes -> chord.positions.map { DiagramPosition(it.baseFret, it.frets, it.fingers, it.barre) }
                    else -> listOfNotNull(InstrumentChordVoicing.lowPosition(chord, strings)?.let {
                        DiagramPosition(it.baseFret, it.frets)
                    })
                }
            }
            var variant by rememberSaveable(chord.id, strings, useCatalogShapes) { mutableIntStateOf(0) }
            Text(
                stringResource(R.string.notes, chord.noteList(flats)),
                color = colors.primary, style = MaterialTheme.typography.titleMedium
            )
            if (positions.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(positions.size) { index ->
                        FilterChip(
                            selected = index == variant,
                            onClick = { variant = index },
                            label = { Text(stringResource(R.string.chord_shape_number, index + 1)) },
                            shape = CircleShape
                        )
                    }
                }
            }
            val position = positions.getOrNull(variant) ?: positions.firstOrNull()
            if (position == null) {
                Text(stringResource(if (strings.isEmpty()) R.string.chord_without_strings else R.string.chord_shape_unavailable))
            } else {
                ChordDiagram(chord.name(flats), position, strings, leftHanded, flats)
                Text(stringResource(R.string.chord_string_legend), style = MaterialTheme.typography.bodySmall)
                Text(
                    if (useCatalogShapes) stringResource(R.string.finger_legend)
                    else stringResource(R.string.chord_description_for_instrument, instrumentName),
                    color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun PianoChordContent(chord: Chord, flats: Boolean, a4: Double) {
    val tones = remember(chord, flats) { ChordCatalog.pianoTones(chord, flats) }
    val marked = remember(tones) { tones.map { it.midi }.toSet() }
    val root = tones.first().midi
    val play = rememberPianoPreview(a4)
    var selected by remember(chord) { mutableStateOf<Int?>(null) }
    val colors = MaterialTheme.colorScheme
    Text(
        stringResource(R.string.notes, tones.joinToString(" · ") { "${it.name}${it.octave}" }),
        Modifier.testTag("piano_chord_notes"), color = colors.primary,
        style = MaterialTheme.typography.titleMedium
    )
    Text(
        stringResource(R.string.chord_degrees, tones.joinToString(" · ") { it.degree }),
        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.chord_root_position), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        selected?.let { midi ->
            val tone = tones.find { it.midi == midi }
            Text(
                if (tone != null) "${tone.name}${tone.octave}" else MusicTheoryService.noteFromMidi(midi).display(preference(flats)),
                style = MaterialTheme.typography.labelLarge, color = colors.primary
            )
        }
    }
    CompactPianoKeyboard(
        firstMidi = root,
        lastMidi = maxOf(root + 12, tones.last().midi),
        marked = marked,
        root = MusicTheoryService.noteFromMidi(root).pitchClass,
        flats = flats,
        modifier = Modifier.fillMaxWidth().height(142.dp),
        selectedMidi = selected,
        onKeyPress = { midi ->
            selected = midi
            play(setOf(midi))
        }
    )
    Button(
        onClick = {
            selected = null
            play(marked)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("piano_play_chord")
    ) {
        Icon(Icons.Outlined.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.piano_chord_play))
    }
}

private data class DiagramPosition(
    val baseFret: Int,
    val frets: List<Int>,
    val fingers: List<Int> = List(frets.size) { 0 },
    val barre: Barre? = null
)

@Composable
private fun ChordDiagram(
    name: String,
    position: DiagramPosition,
    strings: List<GuitarString>,
    leftHanded: Boolean,
    flats: Boolean
) {
    // Keep the instrument's physical order, including re-entrant tunings such as the ukulele.
    val indices = if (leftHanded) strings.indices.reversed() else strings.indices
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val labels = strings.map { it.label(flats) }
    val description = stringResource(R.string.diagram_description, name) + ". " + indices.joinToString(". ") { i ->
        val string = context.getString(R.string.string_target, strings[i].number, labels[i])
        val action = when (val fret = position.frets[i]) {
            -1 -> context.getString(R.string.chord_string_muted)
            0 -> context.getString(R.string.chord_string_open)
            else -> context.getString(R.string.fret_label, position.baseFret + fret - 1)
        }
        "$string, $action"
    }
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER } }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Wide custom tunings can have up to 12 strings. Keep labels readable on narrow displays.
        val width = maxOf(maxWidth, (64 + (strings.size - 1) * 32).dp)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.width(width).height(248.dp).semantics { contentDescription = description }) {
                val top = 26.dp.toPx()
                val bottom = size.height - 44.dp.toPx()
                val fretStep = (bottom - top) / 5
                val stringStep = minOf(50.dp.toPx(), (size.width - 64.dp.toPx()) / (strings.size - 1).coerceAtLeast(1))
                val center = size.width / 2 + 10.dp.toPx()
                val left = center - (strings.size - 1) * stringStep / 2
                val right = center + (strings.size - 1) * stringStep / 2
                val radius = 11.dp.toPx()
                fun stringX(i: Int) = left + (if (leftHanded) strings.lastIndex - i else i) * stringStep
                fun fretY(relative: Int) = top + (relative - .5f) * fretStep
                fun label(value: String, x: Float, y: Float, color: Color, bold: Boolean = false) {
                    paint.color = color.toArgb()
                    paint.isFakeBoldText = bold
                    paint.textSize = minOf(12.sp.toPx(), 14.dp.toPx())
                    val baseline = y - (paint.ascent() + paint.descent()) / 2
                    drawContext.canvas.nativeCanvas.drawText(value, x, baseline, paint)
                }
                val extension = if (strings.size == 1) 18.dp.toPx() else 0f
                for (line in 0..5) {
                    val y = top + line * fretStep
                    val nut = line == 0 && position.baseFret == 1
                    drawLine(
                        if (nut) colors.onSurface else colors.outlineVariant,
                        Offset(left - extension, y), Offset(right + extension, y),
                        strokeWidth = if (nut) 4.dp.toPx() else 1.2.dp.toPx(), cap = StrokeCap.Round
                    )
                    if (line > 0) {
                        label(
                            (position.baseFret + line - 1).toString(),
                            left - extension - 28.dp.toPx(), fretY(line), colors.onSurfaceVariant
                        )
                    }
                }
                strings.forEachIndexed { i, string ->
                    val x = stringX(i)
                    drawLine(colors.outline, Offset(x, top), Offset(x, bottom), 1.2.dp.toPx())
                    label(labels[i], x, bottom + 14.dp.toPx(), colors.onSurface, bold = true)
                    label(string.number.toString(), x, bottom + 31.dp.toPx(), colors.onSurfaceVariant)
                }
                val bar = position.barre
                if (bar != null) {
                    val y = fretY(bar.fret)
                    val start = stringX(bar.firstString)
                    val end = stringX(bar.lastString)
                    drawLine(colors.primary, Offset(start, y), Offset(end, y), radius * 2, StrokeCap.Round)
                    label(position.fingers[bar.firstString].toString(), (start + end) / 2, y, colors.onPrimary, true)
                }
                strings.indices.forEach { i ->
                    val x = stringX(i)
                    val y = 11.dp.toPx()
                    val mark = 4.dp.toPx()
                    when (val fret = position.frets[i]) {
                        -1 -> {
                            drawLine(colors.onSurfaceVariant, Offset(x - mark, y - mark), Offset(x + mark, y + mark), 2.dp.toPx(), StrokeCap.Round)
                            drawLine(colors.onSurfaceVariant, Offset(x + mark, y - mark), Offset(x - mark, y + mark), 2.dp.toPx(), StrokeCap.Round)
                        }
                        0 -> drawCircle(colors.primary, mark + 1.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
                        else -> {
                            if (bar != null && fret == bar.fret && i in bar.firstString..bar.lastString) return@forEach
                            drawCircle(colors.primary, radius, Offset(x, fretY(fret)))
                            val finger = position.fingers[i]
                            if (finger > 0) label(finger.toString(), x, fretY(fret), colors.onPrimary, true)
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Chord diagrams", showBackground = true, widthDp = 300, heightDp = 760)
@Composable
private fun ChordDiagramPreview() {
    MaterialTheme {
        Column {
            listOf("e-major", "c-major", "c-m").forEach { id ->
                val chord = ChordCatalog.all.first { it.id == id }
                val shape = if (id == "c-major") chord.positions.last() else chord.positions.first()
                ChordDiagram(
                    chord.displayName, DiagramPosition(shape.baseFret, shape.frets, shape.fingers, shape.barre),
                    TuningPreset.STANDARD.strings, leftHanded = id == "c-m", flats = false
                )
            }
        }
    }
}
