@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.Surface
import android.view.TextureView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.guitartunerchords.audio.AudioInputProfile
import com.example.guitartunerchords.chords.Chord
import com.example.guitartunerchords.chords.ChordCatalog
import com.example.guitartunerchords.chords.ChordDialog
import com.example.guitartunerchords.chords.ChordsScreen
import com.example.guitartunerchords.chords.RecentChordsRepository
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.data.CustomTuningRepository
import com.example.guitartunerchords.data.GuitarHeadstockStyle
import com.example.guitartunerchords.data.ThemeMode
import com.example.guitartunerchords.eartraining.EarTrainingScreen
import com.example.guitartunerchords.favorites.FavoritesRepository
import com.example.guitartunerchords.fretboard.FretboardScreen
import com.example.guitartunerchords.piano.PianoScreen
import com.example.guitartunerchords.tuner.NoiseCalibrationState
import com.example.guitartunerchords.tuner.TunerStatus
import com.example.guitartunerchords.tuner.TunerUiState
import com.example.guitartunerchords.tuner.TunerViewModel
import com.example.guitartunerchords.ui.GuitarDarkColors
import com.example.guitartunerchords.ui.GuitarLightColors
import com.example.guitartunerchords.ui.GuitarShapes
import com.example.guitartunerchords.ui.GuitarTypography
import com.example.guitartunerchords.ui.TunerPanel
import com.example.guitartunerchords.ui.instrument.HeadstockPreview
import com.example.guitartunerchords.ui.instrumentLabel
import com.example.guitartunerchords.ui.shortPresetLabel
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class Tab { TUNER, FRETBOARD, CHORDS, SETTINGS }
private enum class PermissionUi { NONE, RATIONALE, PERMANENTLY_DENIED }
private enum class MicrophoneRequest { TUNER, NOISE_CALIBRATION }

/** Video surface that preserves the full source frame and its original proportions. */
private class StartupVideoTextureView(
    context: Context,
    private val onPrepared: () -> Unit,
    private val onFailure: () -> Unit
) : TextureView(context), TextureView.SurfaceTextureListener {
    private var player: MediaPlayer? = null
    private var outputSurface: Surface? = null
    private var videoWidth = 0
    private var videoHeight = 0
    private var firstFrameDelivered = false

    init {
        setBackgroundColor(android.graphics.Color.BLACK)
        surfaceTextureListener = this
    }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
        outputSurface = Surface(texture)
        runCatching {
            MediaPlayer().apply {
                setDataSource(context, Uri.parse("android.resource://${context.packageName}/${R.raw.startup_tuner}"))
                setSurface(outputSurface)
                isLooping = true
                setOnVideoSizeChangedListener { _, videoW, videoH ->
                    this@StartupVideoTextureView.videoWidth = videoW
                    this@StartupVideoTextureView.videoHeight = videoH
                    applyFitCenter()
                }
                setOnPreparedListener { mediaPlayer ->
                    this@StartupVideoTextureView.videoWidth = mediaPlayer.videoWidth
                    this@StartupVideoTextureView.videoHeight = mediaPlayer.videoHeight
                    applyFitCenter()
                    mediaPlayer.start()
                }
                setOnErrorListener { _, _, _ ->
                    onFailure()
                    true
                }
                prepareAsync()
            }.also { player = it }
        }.onFailure { onFailure() }
    }

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = applyFitCenter()
    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) {
        if (!firstFrameDelivered && player?.isPlaying == true) {
            firstFrameDelivered = true
            onPrepared()
        }
    }
    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        release()
        return true
    }

    fun release() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        outputSurface?.release()
        outputSurface = null
    }

    private fun applyFitCenter() {
        if (width == 0 || height == 0 || videoWidth == 0 || videoHeight == 0) return
        val viewAspect = width.toFloat() / height
        val videoAspect = videoWidth.toFloat() / videoHeight
        // TextureView initially fills its bounds. Shrink only one axis to restore the
        // source aspect ratio, so the musician is never cropped from the frame.
        val scaleX: Float
        val scaleY: Float
        if (videoAspect > viewAspect) {
            scaleX = 1f
            scaleY = viewAspect / videoAspect
        } else {
            scaleX = videoAspect / viewAspect
            scaleY = 1f
        }
        setTransform(Matrix().apply {
            setScale(scaleX, scaleY, width / 2f, height / 2f)
        })
    }
}

class MainActivity : ComponentActivity() {
    private val tuner: TunerViewModel by viewModels()
    private var permissionUi by mutableStateOf(PermissionUi.NONE)
    private var microphoneRequest = MicrophoneRequest.TUNER
    private var permissionRequested = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val permissionRequest = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                permissionUi = PermissionUi.NONE
                when (microphoneRequest) {
                    MicrophoneRequest.TUNER -> tuner.start()
                    MicrophoneRequest.NOISE_CALIBRATION -> tuner.beginNoiseCalibration()
                }
            } else {
                if (microphoneRequest == MicrophoneRequest.NOISE_CALIBRATION) tuner.onNoiseCalibrationPermissionDenied()
                permissionUi = if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) PermissionUi.RATIONALE else PermissionUi.PERMANENTLY_DENIED
            }
        }
        fun requestMicrophone(request: MicrophoneRequest) {
            microphoneRequest = request
            if (hasMicrophonePermission()) {
                permissionUi = PermissionUi.NONE
                if (request == MicrophoneRequest.TUNER) tuner.start() else tuner.beginNoiseCalibration()
            } else {
                permissionRequested = true
                permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
        setContent {
            val appSettings by tuner.settings.collectAsStateWithLifecycle()
            val dark = when (appSettings.theme) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme() }
            val colors = if (appSettings.dynamicColors && android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) androidx.compose.material3.dynamicDarkColorScheme(this) else androidx.compose.material3.dynamicLightColorScheme(this)
            } else if (dark) GuitarDarkColors else GuitarLightColors
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = !dark
                }
            }
            MaterialTheme(colorScheme = colors, typography = GuitarTypography, shapes = GuitarShapes) {
                // A few device decoders crash on the supplied, web-reencoded MP4 before the
                // first Compose frame. Keep application startup independent from that media.
                GuitarApp(tuner, permissionUi,
                    onAutoStart = {
                        if (!permissionRequested || hasMicrophonePermission()) requestMicrophone(MicrophoneRequest.TUNER)
                    },
                    onRequestMic = { requestMicrophone(MicrophoneRequest.TUNER) },
                    onRequestCalibrationMic = { requestMicrophone(MicrophoneRequest.NOISE_CALIBRATION) },
                    onRepeatPermission = { requestMicrophone(microphoneRequest) },
                    onDismissPermission = { permissionUi = PermissionUi.NONE },
                    onOpenSettings = {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                    }
                )
            }
        }
    }
    private fun hasMicrophonePermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    override fun onResume() {
        super.onResume()
        if (hasMicrophonePermission()) permissionUi = PermissionUi.NONE
    }

    override fun onStop() { super.onStop(); tuner.stop() }
}

/** Keeps the splash until the player has rendered a real video frame. */
@Composable private fun StartupVideoSplash(onFinished: () -> Unit) {
    var firstVideoFrame by remember { mutableStateOf(false) }
    var playbackFailed by remember { mutableStateOf(false) }
    var videoView by remember { mutableStateOf<StartupVideoTextureView?>(null) }
    DisposableEffect(Unit) { onDispose { videoView?.release() } }
    LaunchedEffect(firstVideoFrame, playbackFailed) {
        when {
            playbackFailed -> onFinished()
            firstVideoFrame -> {
                // Make the animation visible even when the app itself starts very quickly.
                delay(650)
                onFinished()
            }
        }
    }
    AndroidView(
        factory = { context ->
            StartupVideoTextureView(
                context,
                onPrepared = { firstVideoFrame = true },
                onFailure = { playbackFailed = true }
            )
                .also { videoView = it }
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable private fun GuitarApp(vm: TunerViewModel, permissionUi: PermissionUi, onAutoStart: () -> Unit, onRequestMic: () -> Unit, onRequestCalibrationMic: () -> Unit, onRepeatPermission: () -> Unit, onDismissPermission: () -> Unit, onOpenSettings: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.TUNER) }
    val context = LocalContext.current
    val favorites = remember { FavoritesRepository(context) }
    val favoriteIds by favorites.ids.collectAsStateWithLifecycle(emptySet())
    val recent = remember { RecentChordsRepository(context) }
    val recentIds by recent.ids.collectAsStateWithLifecycle(emptyList())
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tunerState by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedChord by remember { mutableStateOf<Chord?>(null) }
    var showingEarTraining by rememberSaveable { mutableStateOf(false) }
    var showingPiano by rememberSaveable { mutableStateOf(false) }
    // Both reference tabs follow the chosen instrument without replacing the tuner's string targets.
    var pianoDiagrams by rememberSaveable { mutableStateOf(false) }
    val viewingDiagram = tab == Tab.FRETBOARD || tab == Tab.CHORDS
    val pianoOptions = viewingDiagram && pianoDiagrams
    var pianoStartMidi by rememberSaveable { mutableIntStateOf(60) } // C4
    var showingCustomTunings by remember { mutableStateOf(false) }
    var showingTunerOptions by rememberSaveable { mutableStateOf(false) }
    var showingModes by rememberSaveable { mutableStateOf(false) }
    var showingProfiles by rememberSaveable { mutableStateOf(false) }
    val tabState = rememberSaveableStateHolder()
    val instrumentName = if (pianoOptions) stringResource(R.string.piano) else instrumentLabel(tunerState.instrumentTuning)
    Surface(Modifier.fillMaxSize()) {
        if (showingPiano) {
            PianoScreen(
                a4 = settings.a4, flats = settings.flats, startMidi = pianoStartMidi,
                onStartChange = { pianoStartMidi = it },
                whiteKeys = settings.pianoWhiteKeys,
                onWhiteKeysChange = { resize ->
                    vm.updateSettings { it.copy(pianoWhiteKeys = resize(it.pianoWhiteKeys)) }
                },
                onBack = { showingPiano = false }
            )
        } else if (showingEarTraining) {
            EarTrainingScreen(settings.flats, onBack = { showingEarTraining = false }, tuner = vm, onRequestMic = onRequestMic)
        } else {
            Column {
                AnimatedContent(tab, Modifier.weight(1f), label = "tab") { current ->
                    tabState.SaveableStateProvider(current.name) {
                        when (current) {
                            Tab.TUNER -> TunerScreen(
                                vm, onAutoStart, onRequestMic,
                                onOpenOptions = { showingTunerOptions = true },
                                onOpenPiano = { showingPiano = true },
                                onOpenTraining = { showingEarTraining = true }
                            )
                            Tab.FRETBOARD -> FretboardScreen(settings.flats, tuner = vm,
                                onOpenTunerOptions = { showingTunerOptions = true }, piano = pianoDiagrams)
                            Tab.CHORDS -> ChordsScreen(
                                ChordCatalog.all, favoriteIds, recentIds, settings.flats, instrumentName,
                                tunerState.targetStrings, usesCatalogShapes(tunerState),
                                { scope.launch { favorites.toggle(it) } },
                                { chord ->
                                    scope.launch { recent.opened(chord.id) }
                                    selectedChord = chord
                                },
                                { scope.launch { recent.clear() } },
                                onOpenTunerOptions = { showingTunerOptions = true },
                                piano = pianoDiagrams
                            )
                            Tab.SETTINGS -> SettingsScreen(vm, onRequestCalibrationMic,
                                onOpenOptions = { showingTunerOptions = true },
                                onOpenCustom = { showingCustomTunings = true })
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    Tab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item, onClick = { tab = item },
                            icon = { Icon(tabIcon(item), null) },
                            label = { Text(stringResource(tabLabel(item)), maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        }
    }
    if (showingTunerOptions) TunerOptionsDialog(
        isVoice = tunerState.instrumentTuning.id == InstrumentTunings.voice.id,
        piano = pianoOptions,
        instrumentName = instrumentName,
        tuningPreset = tunerState.preset,
        headstockStrings = tunerState.targetStrings.size.takeIf { tunerState.canChooseHeadstock },
        headstockStyle = settings.guitarHeadstockStyle,
        selectHeadstock = { style ->
            vm.updateSettings { current -> current.copy(guitarHeadstockStyle = style) }
            showingTunerOptions = false
        },
        dismiss = { showingTunerOptions = false },
        openProfiles = { showingTunerOptions = false; showingProfiles = true },
        openModes = { showingTunerOptions = false; showingModes = true }
    )
    if (showingModes) TunerSelectionDialog(
        title = stringResource(R.string.tuning_mode),
        entries = when {
            tunerState.instrumentTuning.isUserCreated -> listOf(TuningPreset.CHROMATIC, TuningPreset.CUSTOM)
            tunerState.instrumentTuning.id == InstrumentTunings.standardGuitar.id -> TuningPreset.entries
            else -> listOf(TuningPreset.CHROMATIC, TuningPreset.STANDARD, TuningPreset.CUSTOM)
        },
        label = { stringResource(presetLabel(it)) },
        isSelected = { it == tunerState.preset },
        select = {
            showingModes = false
            if (it == TuningPreset.CUSTOM) showingCustomTunings = true else vm.preset(it)
        },
        dismiss = { showingModes = false; showingTunerOptions = true }
    )
    if (showingCustomTunings) {
        val repository = remember(context) { CustomTuningRepository(context) }
        CustomTuningsDialog(repository, tunerState.instrumentTuning.id, {
            pianoDiagrams = false
            vm.selectInstrument(it)
        }) { showingCustomTunings = false }
    }
    if (showingProfiles) TunerSelectionDialog(
        title = stringResource(R.string.instrument_profile),
        entries = InstrumentTunings.all,
        label = { instrumentLabel(it) },
        isSelected = { !pianoOptions && it.id == tunerState.instrumentTuning.id },
        select = {
            if (!pianoOptions || it.id != tunerState.instrumentTuning.id) vm.selectInstrument(it)
            pianoDiagrams = false
            showingProfiles = false
        },
        dismiss = { showingProfiles = false; showingTunerOptions = true },
        extraItem = {
            ChoiceRow(stringResource(R.string.piano), pianoOptions, onClick = {
                showingProfiles = false
                pianoDiagrams = true
                if (!viewingDiagram) showingPiano = true
            })
        }
    )
    selectedChord?.let { chord ->
        ChordDialog(
            chord, settings.leftHanded, settings.flats, instrumentName, tunerState.targetStrings,
            usesCatalogShapes(tunerState), piano = pianoDiagrams, a4 = settings.a4,
            onDismiss = { selectedChord = null }
        )
    }
    if (permissionUi != PermissionUi.NONE) PermissionDialog(permissionUi, onRepeatPermission, onDismissPermission, onOpenSettings)
}

private fun tabIcon(tab: Tab) = when (tab) {
    Tab.TUNER -> Icons.Outlined.GraphicEq
    Tab.FRETBOARD -> Icons.Outlined.GridOn
    Tab.CHORDS -> Icons.Outlined.LibraryMusic
    Tab.SETTINGS -> Icons.Outlined.Settings
}
private fun tabLabel(tab: Tab) = when (tab) { Tab.TUNER -> R.string.tab_tuner; Tab.FRETBOARD -> R.string.tab_fretboard; Tab.CHORDS -> R.string.tab_chords; Tab.SETTINGS -> R.string.tab_settings }
private fun presetLabel(preset: TuningPreset) = when (preset) { TuningPreset.CHROMATIC -> R.string.preset_chromatic; TuningPreset.STANDARD -> R.string.preset_standard; TuningPreset.DROP_D -> R.string.preset_drop_d; TuningPreset.HALF_DOWN -> R.string.preset_half_down; TuningPreset.WHOLE_DOWN -> R.string.preset_whole_down; TuningPreset.OPEN_G -> R.string.preset_open_g; TuningPreset.OPEN_D -> R.string.preset_open_d; TuningPreset.DADGAD -> R.string.preset_dadgad; TuningPreset.CUSTOM -> R.string.preset_custom }
private fun usesCatalogShapes(state: TunerUiState): Boolean =
    state.instrumentTuning.id == InstrumentTunings.standardGuitar.id &&
        state.capoFret == 0 && state.targetStrings == TuningPreset.STANDARD.strings

@Composable private fun PermissionDialog(state: PermissionUi, request: () -> Unit, dismiss: () -> Unit, openSettings: () -> Unit) {
    val permanent = state == PermissionUi.PERMANENTLY_DENIED
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(if (permanent) R.string.permission_settings else R.string.permission_denied)) }, text = { Text(stringResource(R.string.record_audio_rationale)) }, confirmButton = { Button(onClick = if (permanent) openSettings else request) { Text(stringResource(if (permanent) R.string.open_app_settings else R.string.request_again)) } }, dismissButton = { OutlinedButton(onClick = dismiss) { Text(stringResource(R.string.close)) } })
}

@Composable private fun TunerScreen(
    vm: TunerViewModel,
    onAutoStart: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenOptions: () -> Unit,
    onOpenPiano: () -> Unit,
    onOpenTraining: () -> Unit
) {
    val state by vm.state.collectAsStateWithLifecycle(); val settings by vm.settings.collectAsStateWithLifecycle(); val view = LocalView.current; val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastVibration by remember { mutableLongStateOf(0L) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onAutoStart()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.stop()
        }
    }
    DisposableEffect(state.microphoneActive, settings.keepScreenOn) {
        if (state.microphoneActive && settings.keepScreenOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(state.status, settings.vibration) {
        if (settings.vibration && state.status == TunerStatus.IN_TUNE && SystemClock.elapsedRealtime() - lastVibration > 1_500) {
            context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE)); lastVibration = SystemClock.elapsedRealtime()
        }
    }
    TunerPanel(
        state, settings, onRequestMic, onOpenOptions,
        onOpenPiano, onOpenTraining, onPlay = vm::playString, onAuto = { vm.manual(null) }
    )
}

@Composable
private fun TunerOptionsDialog(
    isVoice: Boolean,
    piano: Boolean,
    instrumentName: String,
    tuningPreset: TuningPreset,
    headstockStrings: Int?,
    headstockStyle: GuitarHeadstockStyle,
    selectHeadstock: (GuitarHeadstockStyle) -> Unit,
    dismiss: () -> Unit,
    openProfiles: () -> Unit,
    openModes: () -> Unit
) = AlertDialog(
    onDismissRequest = dismiss,
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    confirmButton = { Button(onClick = dismiss) { Text(stringResource(R.string.done)) } },
    title = { Text(stringResource(R.string.tuner_options), style = MaterialTheme.typography.titleLarge) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TunerOptionButton(
                icon = when {
                    piano -> Icons.Default.Piano
                    isVoice -> Icons.Outlined.Mic
                    else -> Icons.Default.MusicNote
                },
                title = stringResource(R.string.instrument_profile),
                value = instrumentName,
                onClick = openProfiles
            )
            if (!isVoice && !piano) {
                TunerOptionButton(
                    icon = Icons.Outlined.Tune,
                    title = stringResource(R.string.tuning_mode),
                    value = stringResource(presetLabel(tuningPreset)),
                    onClick = openModes
                )
                if (headstockStrings != null) {
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    HeadstockStyleSelector(headstockStrings, headstockStyle, selectHeadstock)
                } else if (tuningPreset == TuningPreset.CHROMATIC) {
                    Text(stringResource(R.string.chromatic_neck_hint), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
)

@Composable
private fun HeadstockStyleSelector(
    count: Int,
    selected: GuitarHeadstockStyle,
    onSelected: (GuitarHeadstockStyle) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Text(stringResource(R.string.guitar_headstock), style = MaterialTheme.typography.titleMedium)
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GuitarHeadstockStyle.entries.forEach { style ->
            val inline = style == GuitarHeadstockStyle.SIX_INLINE
            val checked = selected == style
            val label = if (inline) stringResource(R.string.headstock_inline_count, count)
                else "${(count + 1) / 2} + ${count / 2}"
            val shape = RoundedCornerShape(22.dp)
            Surface(
                modifier = Modifier.weight(1f).clip(shape)
                    .testTag(if (inline) "choose_inline" else "choose_classic")
                    .selectable(checked, role = Role.RadioButton, onClick = { onSelected(style) }),
                shape = shape,
                color = if (checked) colors.primaryContainer else colors.surfaceContainerLowest,
                border = if (checked) BorderStroke(2.dp, colors.primary) else null
            ) {
                Box {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        HeadstockPreview(inline, count = count)
                        Spacer(Modifier.height(6.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge,
                            color = if (checked) colors.onPrimaryContainer else colors.onSurface)
                    }
                    if (checked) Icon(Icons.Outlined.Check, null,
                        Modifier.align(Alignment.TopEnd).padding(8.dp).size(18.dp), tint = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(text: String, checked: Boolean, onClick: () -> Unit, voice: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(color = if (checked) colors.primaryContainer else Color.Transparent, shape = RoundedCornerShape(12.dp)) {
        Row(
            Modifier.fillMaxWidth().selectable(checked, onClick = onClick, role = Role.RadioButton)
                .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (voice) Icon(Icons.Outlined.Mic, null, Modifier.size(20.dp))
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge,
                color = if (checked) colors.onPrimaryContainer else colors.onSurface)
            if (checked) Icon(Icons.Outlined.Check, null, Modifier.size(20.dp), tint = colors.primary)
        }
    }
}

@Composable private fun TunerOptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun <T> TunerSelectionDialog(
    title: String,
    entries: List<T>,
    label: @Composable (T) -> String,
    isSelected: (T) -> Boolean,
    select: (T) -> Unit,
    dismiss: () -> Unit,
    extraItem: (@Composable () -> Unit)? = null
) = AlertDialog(
    onDismissRequest = dismiss,
    confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.done)) } },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
        LazyColumn(Modifier.testTag("tuner_choices")) {
            if (extraItem != null) item { extraItem() }
            items(entries) { entry ->
                ChoiceRow(label(entry), isSelected(entry), { select(entry) }, voice = entry == InstrumentTunings.voice)
            }
        }
    }
)

@Composable private fun AudioDiagnosticsCard(state: TunerUiState, hasCalibration: Boolean, vm: TunerViewModel, onRequestCalibrationMic: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.audio_diagnostics_values, state.rmsDbfs, state.noiseFloorDbfs, state.snrDb, state.gateDbfs, state.confidence * 100, state.clippingPercent))
            state.diagnostics?.let { Text(stringResource(R.string.audio_input_values, it.sampleRate, it.encoding.name, it.bufferSize, it.dspWindowSize)) }
            Text(stringResource(R.string.calibration_hint), style = MaterialTheme.typography.bodySmall)
            when (val calibration = state.noiseCalibration) {
                NoiseCalibrationState.Idle -> Unit
                is NoiseCalibrationState.Calibrating -> {
                    Text(stringResource(R.string.calibration_running), style = MaterialTheme.typography.bodySmall)
                    Slider(calibration.progress, {}, enabled = false)
                }
                is NoiseCalibrationState.Success -> Text(stringResource(R.string.calibration_success), color = MaterialTheme.colorScheme.primary)
                NoiseCalibrationState.Error -> Text(stringResource(R.string.calibration_error), color = MaterialTheme.colorScheme.error)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onRequestCalibrationMic, enabled = !state.microphoneActive && state.noiseCalibration !is NoiseCalibrationState.Calibrating) { Text(stringResource(R.string.calibrate_noise)) }
                if (hasCalibration) OutlinedButton(vm::resetNoiseCalibration, enabled = state.noiseCalibration !is NoiseCalibrationState.Calibrating) { Text(stringResource(R.string.reset_calibration)) }
            }
        }
    }
}

@Composable private fun SettingsScreen(vm: TunerViewModel, onRequestCalibrationMic: () -> Unit, onOpenOptions: () -> Unit, onOpenCustom: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle(); val context = LocalContext.current
    val tunerState by vm.state.collectAsStateWithLifecycle()
    var showAudioDiagnostics by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text(stringResource(R.string.settings), Modifier.padding(top = 14.dp), style = MaterialTheme.typography.titleLarge) }
        item {
            SettingsSection(stringResource(R.string.settings_section_tuning), Icons.Default.MusicNote) {
                TunerOptionButton(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.tuner_options),
                    value = "${instrumentLabel(tunerState.instrumentTuning)} · ${shortPresetLabel(tunerState.preset)}",
                    onClick = onOpenOptions
                )
                Spacer(Modifier.height(14.dp))
                Text(stringResource(R.string.reference_a4, settings.a4.roundToInt()), style = MaterialTheme.typography.titleSmall)
                Slider(settings.a4.toFloat(), { value -> vm.updateSettings { it.copy(a4 = value.toDouble()) } }, valueRange = 430f..450f, steps = 19)
                Text(stringResource(R.string.tolerance, settings.tolerance), style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(2, 5, 10)) { value -> FilterChip(settings.tolerance == value, { vm.updateSettings { it.copy(tolerance = value) } }, { Text("±$value") }) }
                }
            }
        }
        item {
            SettingsSection(stringResource(R.string.settings_section_interface), Icons.Default.Settings) {
                SettingToggle(R.string.flats, settings.flats) { vm.updateSettings { s -> s.copy(flats = it) } }
                SettingToggle(R.string.left_handed, settings.leftHanded) { vm.updateSettings { s -> s.copy(leftHanded = it) } }
                SettingToggle(R.string.dynamic_colors, settings.dynamicColors) { vm.updateSettings { s -> s.copy(dynamicColors = it) } }
                Text(stringResource(R.string.theme), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ThemeMode.entries) { mode -> FilterChip(settings.theme == mode, { vm.updateSettings { it.copy(theme = mode) } }, { Text(stringResource(when(mode) { ThemeMode.SYSTEM -> R.string.theme_system; ThemeMode.DARK -> R.string.theme_dark; ThemeMode.LIGHT -> R.string.theme_light })) }) }
                }
            }
        }
        item {
            SettingsSection(stringResource(R.string.settings_section_behavior), Icons.Default.MusicNote) {
                SettingToggle(R.string.vibration, settings.vibration) { vm.updateSettings { s -> s.copy(vibration = it) } }
                SettingToggle(R.string.keep_screen_on, settings.keepScreenOn) { vm.updateSettings { s -> s.copy(keepScreenOn = it) } }
            }
        }
        item {
            SettingsSection(stringResource(R.string.settings_section_audio), Icons.Default.Mic) {
                Text(stringResource(R.string.sensitivity_percent, settings.sensitivity), style = MaterialTheme.typography.titleSmall)
                Slider(settings.sensitivity.toFloat(), { value -> vm.updateSettings { it.copy(sensitivity = value.toInt()) } }, valueRange = 0f..100f, steps = 99)
                Text(stringResource(R.string.audio_profile), style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AudioInputProfile.entries) { profile -> FilterChip(settings.audioProfile == profile, { vm.updateSettings { it.copy(audioProfile = profile) } }, { Text(stringResource(when(profile) { AudioInputProfile.AUTO -> R.string.profile_auto; AudioInputProfile.RAW -> R.string.profile_raw; AudioInputProfile.SENSITIVE -> R.string.profile_sensitive; AudioInputProfile.COMPATIBILITY -> R.string.profile_compatibility })) }) }
                }
            }
        }
        item {
            SettingsSection(stringResource(R.string.settings_section_more), Icons.Default.Settings) {
                SettingsActionButton(Icons.Default.MusicNote, R.string.custom_tunings, onOpenCustom)
                SettingsActionButton(Icons.Default.Mic, R.string.audio_diagnostics) { showAudioDiagnostics = true }
                SettingsActionButton(Icons.Default.Settings, R.string.open_app_settings) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                }
            }
        }
        item {
            Text(stringResource(R.string.privacy_note), Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
        }
    }
    if (showAudioDiagnostics) {
        DisposableEffect(vm) { onDispose { vm.cancelNoiseCalibration() } }
        AlertDialog(
            onDismissRequest = { showAudioDiagnostics = false },
            title = { Text(stringResource(R.string.audio_diagnostics)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                AudioDiagnosticsCard(tunerState, settings.calibratedNoiseFloorDbfs != null, vm, onRequestCalibrationMic)
            } },
            confirmButton = { Button({ showAudioDiagnostics = false }) { Text(stringResource(R.string.done)) } }
        )
    }
}
@Composable private fun CustomTuningsDialog(
    repository: CustomTuningRepository,
    activeId: String,
    select: (InstrumentTuning) -> Unit,
    dismiss: () -> Unit
) {
    val tunings by repository.tunings.collectAsStateWithLifecycle(emptyList())
    val defaultId by repository.defaultId.collectAsStateWithLifecycle(null)
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("E2 A2 D3 G3 B3 E4") }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var menuId by remember { mutableStateOf<String?>(null) }
    var deleteId by remember { mutableStateOf<String?>(null) }
    val scroll = rememberScrollState()

    fun saveChange(change: suspend () -> Unit) {
        scope.launch {
            error = null
            try {
                change()
            } catch (_: IllegalArgumentException) {
                error = R.string.invalid_tuning
            } catch (_: java.io.IOException) {
                error = R.string.tuning_save_error
            }
        }
    }

    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text(stringResource(R.string.custom_tunings)) },
        confirmButton = { Button(dismiss) { Text(stringResource(R.string.done)) } },
        text = {
            Column(Modifier.verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.tuning_name)) })
                OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.tuning_notes)) })
                Button({
                    saveChange {
                        val saved = repository.save(editingId, name, notes)
                        if (saved.id == activeId) select(saved)
                        name = ""
                        editingId = null
                    }
                }) { Text(stringResource(R.string.save_tuning)) }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                tunings.forEach { tuning ->
                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (tuning.id == defaultId) "${tuning.name} ★" else tuning.name)
                            Text(repository.notesText(tuning), style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton({ select(tuning); dismiss() }) { Text(stringResource(R.string.apply)) }
                        Box {
                            IconButton({ menuId = tuning.id }) {
                                Icon(Icons.Default.MoreVert, stringResource(R.string.tuning_actions, tuning.name))
                            }
                            DropdownMenu(expanded = menuId == tuning.id, onDismissRequest = { menuId = null }) {
                                DropdownMenuItem({ Text(stringResource(R.string.default_tuning)) }, {
                                    menuId = null
                                    saveChange { repository.setDefault(tuning.id) }
                                })
                                DropdownMenuItem({ Text(stringResource(R.string.duplicate)) }, {
                                    menuId = null
                                    saveChange { repository.duplicate(tuning) }
                                })
                                DropdownMenuItem({ Text(stringResource(R.string.edit)) }, {
                                    menuId = null
                                    editingId = tuning.id
                                    name = tuning.name
                                    notes = repository.notesText(tuning)
                                    scope.launch { scroll.animateScrollTo(0) }
                                })
                                DropdownMenuItem({ Text(stringResource(R.string.delete)) }, {
                                    menuId = null
                                    deleteId = tuning.id
                                })
                            }
                        }
                    }
                }
            }
        }
    )
    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.delete_tuning)) },
            text = { Text(stringResource(R.string.delete_tuning_confirm)) },
            confirmButton = {
                Button({
                    deleteId = null
                    saveChange {
                        repository.delete(id)
                        if (editingId == id) { editingId = null; name = "" }
                        if (activeId == id) select(InstrumentTunings.standardGuitar)
                    }
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton({ deleteId = null }) { Text(stringResource(R.string.close)) } }
        )
    }
}

@Composable private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable private fun SettingToggle(label: Int, selected: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().toggleable(selected, role = Role.Switch, onValueChange = onChange).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(12.dp))
        Switch(checked = selected, onCheckedChange = null)
    }
}

@Composable private fun SettingsActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(label), Modifier.weight(1f), textAlign = TextAlign.Start)
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
    }
}
