package com.example.guitartunerchords.piano

import android.app.Activity
import android.view.MotionEvent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.RequestDisallowInterceptTouchEvent
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.MusicTheoryService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PianoScreen(
    a4: Double,
    flats: Boolean,
    startMidi: Int,
    onStartChange: (Int) -> Unit,
    whiteKeys: Int?,
    onWhiteKeysChange: ((Int?) -> Int?) -> Unit,
    onPcmWritten: ((ShortArray) -> Unit)? = null,
    onBack: () -> Unit
) {
    var fullscreen by rememberSaveable { mutableStateOf(true) }
    var sustain by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(PianoPlayMode.SINGLE) }
    val close = {
        // Android can save this composition after navigation but before the next frame.
        // A newly opened piano must never restore the collapsed state of the closed one.
        fullscreen = true
        onBack()
    }
    BackHandler { if (fullscreen) fullscreen = false else close() }
    if (fullscreen) HideSystemBars()

    val context = LocalContext.current
    val player = remember(context, onPcmWritten) {
        PianoPlayer(context, onPcmWritten) { Toast.makeText(context, R.string.piano_output_error, Toast.LENGTH_SHORT).show() }
    }
    DisposableEffect(player) { onDispose { player.close() } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val touches = remember { PianoTouchCheck() }
    val preference = if (flats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val currentSustain by rememberUpdatedState(sustain)
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) player.prepare(currentSustain)
            if (event == Lifecycle.Event.ON_PAUSE) player.stopAll()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    // Keep controls clear of the camera cutout. In landscape the keys extend to both edges.
    val insets = if (fullscreen) WindowInsets.displayCutout.only(WindowInsetsSides.Vertical)
        else WindowInsets.safeDrawing
    BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(insets)) {
        val wide = maxWidth >= 700.dp
        val keyboard = remember(startMidi, wide, whiteKeys) {
            PianoKeyboard.forPlaying(startMidi, wide, whiteKeys)
        }
        val input = remember(player, a4, mode) { PianoInput(player, a4, mode) }
        DisposableEffect(input, keyboard, lifecycle, fullscreen) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE) {
                    touches.release()
                    input.releaseKeys()
                }
            }
            lifecycle.addObserver(observer)
            onDispose {
                lifecycle.removeObserver(observer)
                touches.release()
                // Changing the range or zoom releases fingers but keeps the pedal and chosen chord.
                input.releaseKeys()
            }
        }

        val twoRows = maxWidth < (if (fullscreen) 536.dp else 584.dp)
        val showModeLabel = twoRows && maxWidth >= 340.dp
        val playControls: @Composable RowScope.() -> Unit = {
            SustainPedal(sustain) { enabled ->
                sustain = enabled
                player.sustain(enabled)
            }
            PlayModeMenu(
                mode,
                showLabel = showModeLabel,
                modifier = if (twoRows) Modifier.weight(1f, fill = false) else Modifier,
                onCheckTouches = touches::start
            ) { mode = it }
            ZoomControls(keyboard.whiteCount, automatic = whiteKeys == null, onChange = onWhiteKeysChange)
        }
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .height(if (twoRows) 48.dp else 56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!fullscreen) {
                    IconButton(close) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
                }
                val octaves by remember(keyboard, input, whiteKeys) {
                    // Keep multi-octave titles stable when the two hands alternate.
                    val range = keyboard.displayedOctaves(null)
                    derivedStateOf {
                        if (whiteKeys == null && range.first == range.last) keyboard.displayedOctaves(input.lastNote)
                        else range
                    }
                }
                RangeControls(keyboard, octaves, whiteKeys == null, onStartChange, Modifier.weight(1f))
                if (!twoRows) playControls()
                IconButton({ fullscreen = !fullscreen }) {
                    if (fullscreen) Icon(Icons.Default.FullscreenExit, stringResource(R.string.piano_exit_fullscreen))
                    else Icon(Icons.Default.Fullscreen, stringResource(R.string.piano_fullscreen))
                }
            }
            if (twoRows) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) { playControls() }
            }
            TouchCheckBar(touches)
            if (mode == PianoPlayMode.CUSTOM) ChordControls(input)
            PianoKeys(
                keyboard, preference, input, touches,
                Modifier.weight(1f).fillMaxWidth().padding(if (fullscreen) 0.dp else 8.dp)
            )
        }
    }
}

@Composable
private fun ZoomControls(count: Int, automatic: Boolean, onChange: ((Int?) -> Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val limits = PianoKeyboard.WHITE_KEY_COUNTS
    val label = stringResource(R.string.piano_zoom_auto)
    // Apply each tap to the latest saved count, even when taps arrive faster than recomposition.
    fun step(delta: Int) = onChange { saved -> ((saved ?: count) + delta).coerceIn(limits) }
    Box {
        // Match the pedal's visual height while keeping three full 48 dp touch targets.
        Spacer(Modifier.matchParentSize().padding(vertical = 7.dp)
            .background(colors.surfaceContainerHigh, RoundedCornerShape(50)))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { step(1) }, enabled = count < limits.last) {
                Icon(Icons.Outlined.ZoomOut, stringResource(R.string.piano_zoom_out), Modifier.size(20.dp))
            }
            Box(
                Modifier.size(48.dp)
                    .semantics { contentDescription = label; selected = automatic }
                    .clickable(role = Role.Button) { onChange { null } }
                    .padding(vertical = 7.dp)
                    .background(if (automatic) colors.primary else Color.Transparent, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    stringResource(R.string.piano_auto), style = MaterialTheme.typography.labelMedium,
                    color = if (automatic) colors.onPrimary else colors.onSurfaceVariant, maxLines = 1
                )
            }
            IconButton(onClick = { step(-1) }, enabled = count > limits.first) {
                Icon(Icons.Outlined.ZoomIn, stringResource(R.string.piano_zoom_in), Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun SustainPedal(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.piano_sustain)
    Box(
        Modifier.width(76.dp).height(48.dp)
            .testTag("piano_pedal")
            .semantics { contentDescription = label }
            .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 3.dp, vertical = 7.dp)
            .background(if (enabled) colors.primary else colors.surfaceContainerHigh, RoundedCornerShape(50)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            stringResource(R.string.piano_pedal),
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun modeLabel(mode: PianoPlayMode) = when (mode) {
    PianoPlayMode.SINGLE -> R.string.piano_mode_single
    PianoPlayMode.MAJOR -> R.string.piano_mode_major
    PianoPlayMode.MINOR -> R.string.piano_mode_minor
    PianoPlayMode.CUSTOM -> R.string.piano_mode_custom
}

@Composable
private fun PlayModeMenu(
    mode: PianoPlayMode,
    showLabel: Boolean,
    modifier: Modifier,
    onCheckTouches: () -> Unit,
    onChange: (PianoPlayMode) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(R.string.piano_play_mode)
    val label = stringResource(modeLabel(mode))
    val colors = MaterialTheme.colorScheme
    val active = mode != PianoPlayMode.SINGLE
    Box(modifier) {
        Row(
            Modifier.height(48.dp).widthIn(min = 48.dp)
                .testTag("piano_mode")
                .semantics { contentDescription = title; stateDescription = label }
                .clickable(role = Role.Button) { open = true }
                .padding(vertical = 7.dp, horizontal = 3.dp)
                .background(if (active) colors.primaryContainer else colors.surfaceContainerHigh, RoundedCornerShape(50))
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val tint = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
            if (showLabel) {
                Text(
                    label, Modifier.weight(1f, fill = false).clearAndSetSemantics {},
                    color = tint, style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Icon(Icons.Default.ArrowDropDown, null, Modifier.size(18.dp), tint)
            } else {
                Icon(Icons.Outlined.LibraryMusic, null, Modifier.size(20.dp), tint)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.testTag("piano_mode_menu")) {
            PianoPlayMode.entries.forEach { choice ->
                if (choice == PianoPlayMode.MAJOR) {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.piano_mode_hint),
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary
                    )
                }
                val checked = choice == mode
                DropdownMenuItem(
                    text = { Text(stringResource(modeLabel(choice))) },
                    onClick = {
                        open = false
                        onChange(choice)
                    },
                    modifier = Modifier.semantics { selected = checked },
                    trailingIcon = { if (checked) Icon(Icons.Default.Check, null, tint = colors.primary) }
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.piano_touch_check)) },
                onClick = {
                    open = false
                    onCheckTouches()
                },
                modifier = Modifier.testTag("open_touch_check"),
                trailingIcon = { Icon(Icons.Outlined.TouchApp, null) }
            )
        }
    }
}

@Composable
private fun HideSystemBars() {
    val view = LocalView.current
    val window = (LocalContext.current as? Activity)?.window ?: return
    DisposableEffect(window, view) {
        val controller = WindowCompat.getInsetsController(window, view)
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = previousBehavior
        }
    }
}

internal fun octaveLabel(octave: Int): Int = when (octave) {
    0 -> R.string.piano_octave_subcontra
    1 -> R.string.piano_octave_contra
    2 -> R.string.piano_octave_great
    3 -> R.string.piano_octave_small
    4 -> R.string.piano_octave_one
    5 -> R.string.piano_octave_two
    6 -> R.string.piano_octave_three
    7 -> R.string.piano_octave_four
    8 -> R.string.piano_octave_five
    else -> error("Invalid piano octave $octave")
}

@Composable
private fun RangeControls(
    keyboard: PianoKeyboard,
    octaves: IntRange,
    automatic: Boolean,
    onChange: (Int) -> Unit,
    modifier: Modifier
) {
    val previous = keyboard.previousStart
    val next = keyboard.nextStart
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        IconButton({ previous?.let(onChange) }, enabled = previous != null) {
            Icon(Icons.Default.ChevronLeft, stringResource(if (automatic) R.string.piano_octave_down else R.string.piano_range_down))
        }
        BoxWithConstraints(
            Modifier.weight(1f).testTag("piano_octave_title"),
            contentAlignment = Alignment.Center
        ) {
            val endpointsOnly = octaves.count() > 2 && maxWidth < 75.dp * octaves.count()
            val titles = if (endpointsOnly) listOf(octaves.first, octaves.last) else octaves.toList()
            val space = maxWidth / titles.size
            val showRange = maxWidth >= 200.dp
            val style = when {
                space >= 142.dp -> MaterialTheme.typography.titleMedium
                space >= 118.dp || automatic -> MaterialTheme.typography.labelLarge
                else -> MaterialTheme.typography.labelSmall
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    for (number in titles) {
                        if (number != titles.first()) {
                            Text(if (endpointsOnly) " – " else "  ·  ", style = style, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            stringResource(octaveLabel(number)), Modifier.weight(1f, fill = false),
                            style = style, textAlign = TextAlign.Center, maxLines = 2
                        )
                    }
                }
                if (!automatic) {
                    val low = MusicTheoryService.noteFromMidi(keyboard.first).display()
                    val high = MusicTheoryService.noteFromMidi(keyboard.last).display()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (showRange) {
                            Text("$low – $high  ·  ", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            stringResource(R.string.piano_white_keys, keyboard.whiteCount),
                            style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        IconButton({ next?.let(onChange) }, enabled = next != null) {
            Icon(Icons.Default.ChevronRight, stringResource(if (automatic) R.string.piano_octave_up else R.string.piano_range_up))
        }
    }
}

@Composable
private fun ChordControls(input: PianoInput) {
    val scope = rememberCoroutineScope()
    val count = input.chosen.size
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            if (count == 0) stringResource(R.string.piano_chord_pick)
            else stringResource(R.string.piano_chord_count, count, PianoSynth.MAX_VOICES),
            Modifier.weight(1f), style = MaterialTheme.typography.labelLarge
        )
        TextButton(
            onClick = input::clearSelection, enabled = count > 0,
            modifier = Modifier.testTag("chord_clear")
        ) { Text(stringResource(R.string.clear)) }
        Button(
            onClick = { input.playSelection(scope) }, enabled = count > 0,
            modifier = Modifier.testTag("chord_play")
        ) { Text(stringResource(R.string.piano_chord_play)) }
    }
}

/** Multiple fingers on one key share a voice until the last finger leaves. */
private class PianoInput(private val player: PianoPlayer, private val a4: Double, private val mode: PianoPlayMode) {
    var pressed by mutableStateOf(emptySet<Int>())
        private set
    var lastNote by mutableStateOf<Int?>(null)
        private set
    private val fingers = mutableMapOf<Int, Int>()
    private val previews = mutableMapOf<Int, Job>()
    private var roots: Set<Int> = emptySet()
    var chosen by mutableStateOf(emptySet<Int>())
        private set
    private var replay: Set<Int> = emptySet()
    private var replayJob: Job? = null

    private fun toggle(midi: Int) {
        if (mode != PianoPlayMode.CUSTOM) return
        stopReplay()
        if (midi in chosen) chosen = chosen - midi
        else if (chosen.size < PianoSynth.MAX_VOICES) chosen = chosen + midi
    }

    private fun stopReplay() {
        replayJob?.cancel()
        replayJob = null
        if (replay.isNotEmpty()) {
            replay = emptySet()
            updateChord()
        }
    }

    fun clearSelection() {
        chosen = emptySet()
        releaseKeys()
    }

    fun playSelection(scope: CoroutineScope) {
        stopReplay()
        // End short accessibility previews first, so the whole chord starts in the same block.
        previews.values.forEach { it.cancel() }
        previews.clear()
        updateChord()
        replay = chosen
        updateChord()
        replayJob = scope.launch {
            delay(1_500)
            replay = emptySet()
            updateChord()
        }
    }

    fun onTouch(event: MotionEvent, keyboard: PianoKeyboard, size: IntSize): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> fingers.clear()
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN,
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_POINTER_UP -> {
                // Every native event carries a complete snapshot. Pointer indices can change after
                // a lift, and POINTER_UP still contains the finger which is leaving the keyboard.
                val lifted = if (event.actionMasked == MotionEvent.ACTION_POINTER_UP)
                    event.getPointerId(event.actionIndex) else -1
                // Small movements of resting fingers are frequent during two-handed playing.
                // Avoid rebuilding a chord unless a contact actually changes keys.
                if (event.actionMasked == MotionEvent.ACTION_MOVE && event.pointerCount == fingers.size &&
                    size.width > 0 && size.height > 0 && (0 until event.pointerCount).all { i ->
                        fingers[event.getPointerId(i)] ==
                            keyboard.noteAt(event.getX(i) / size.width, event.getY(i) / size.height)
                    }
                ) return true
                if (mode == PianoPlayMode.CUSTOM && size.width > 0 && size.height > 0 &&
                    (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN)
                ) {
                    val i = event.actionIndex
                    val key = keyboard.noteAt(event.getX(i) / size.width, event.getY(i) / size.height)
                    if (key != null && key !in fingers.values) toggle(key)
                }
                fingers.clear()
                if (size.width > 0 && size.height > 0) {
                    for (index in 0 until event.pointerCount) {
                        val id = event.getPointerId(index)
                        if (id == lifted) continue
                        val note = keyboard.noteAt(event.getX(index) / size.width, event.getY(index) / size.height)
                        if (note != null) fingers[id] = note
                    }
                }
            }
            else -> return false
        }
        updateChord()
        return true
    }

    // A semantic click from a screen reader is an independent short key press.
    fun preview(scope: CoroutineScope, midi: Int) {
        toggle(midi)
        previews.remove(midi)?.let { previous ->
            previous.cancel()
            // Repeat a screen reader strike without interrupting another finger's chord.
            val heldElsewhere = mode.soundingNotes(fingers.values + previews.keys)
            for (note in mode.soundingNotes(listOf(midi))) {
                if (note !in heldElsewhere) player.noteOn(note, a4)
            }
        }
        previews[midi] = scope.launch {
            delay(550)
            previews.remove(midi)
            updateChord()
        }
        updateChord()
    }

    // Apply the entire pointer event together, so crossing fingers never retrigger a held note.
    private fun updateChord() {
        val held = fingers.values.toMutableSet()
        held.addAll(previews.keys)
        held.addAll(replay)
        if (held == roots) return
        for (midi in held) if (midi !in roots) lastNote = midi
        if (held.isNotEmpty() && lastNote !in held) lastNote = held.last()
        roots = held
        val notes = mode.soundingNotes(held)
        if (notes != pressed) {
            player.setKeys(notes, a4)
            pressed = notes
        }
    }

    fun releaseKeys() {
        replayJob?.cancel()
        replayJob = null
        replay = emptySet()
        fingers.clear()
        previews.values.forEach { it.cancel() }
        previews.clear()
        updateChord()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun PianoKeys(
    keyboard: PianoKeyboard,
    preference: AccidentalPreference,
    input: PianoInput,
    touches: PianoTouchCheck,
    modifier: Modifier
) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    var keyBedSize by remember { mutableStateOf(IntSize.Zero) }
    val intercept = remember { RequestDisallowInterceptTouchEvent() }
    Column(modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF202423)).padding(4.dp)) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF9D343B)))
        BoxWithConstraints(
            // A single native touch target spans every key, including the black-key overlays.
            Modifier.fillMaxSize().testTag("piano_keys")
                // Request priority for edge keys. Global vendor gestures can still cancel a chord.
                .systemGestureExclusion()
                .onSizeChanged { keyBedSize = it }
                .pointerInteropFilter(requestDisallowInterceptTouchEvent = intercept) { event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            view.requestUnbufferedDispatch(event)
                            intercept(true)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> intercept(false)
                    }
                    touches.observe(event)
                    input.onTouch(event, keyboard, keyBedSize)
                }
        ) {
            PianoKeyFaces(keyboard.layout, preference, input.pressed, input.chosen) { midi ->
                input.preview(scope, midi)
            }
        }
    }
}
