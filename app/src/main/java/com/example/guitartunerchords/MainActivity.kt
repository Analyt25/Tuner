@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.os.Bundle
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.guitartunerchords.audio.AudioInputProfile
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.guitartunerchords.chords.Barre
import com.example.guitartunerchords.chords.Chord
import com.example.guitartunerchords.chords.ChordCatalog
import com.example.guitartunerchords.chords.InstrumentChordVoicing
import com.example.guitartunerchords.chords.RecentChordsRepository
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.data.ThemeMode
import com.example.guitartunerchords.data.GuitarHeadstockStyle
import com.example.guitartunerchords.data.CustomTuningRepository
import com.example.guitartunerchords.eartraining.EarTrainingScreen
import com.example.guitartunerchords.favorites.FavoritesRepository
import com.example.guitartunerchords.fretboard.FretboardScreen
import com.example.guitartunerchords.tuner.TunerMessage
import com.example.guitartunerchords.tuner.NoiseCalibrationState
import com.example.guitartunerchords.tuner.TunerStatus
import com.example.guitartunerchords.tuner.TunerUiState
import com.example.guitartunerchords.tuner.TunerViewModel
import com.example.guitartunerchords.tuner.meterPositionFraction
import com.example.guitartunerchords.ui.GuitarDarkColors
import com.example.guitartunerchords.ui.GuitarLightColors
import com.example.guitartunerchords.ui.GuitarShapes
import com.example.guitartunerchords.ui.GuitarTypography
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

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
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                if (request == MicrophoneRequest.TUNER) tuner.start() else tuner.beginNoiseCalibration()
            } else permissionRequest.launch(Manifest.permission.RECORD_AUDIO)
        }
        setContent {
            val appSettings by tuner.settings.collectAsStateWithLifecycle()
            val dark = when (appSettings.theme) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme() }
            val colors = if (appSettings.dynamicColors && android.os.Build.VERSION.SDK_INT >= 31) {
                if (dark) androidx.compose.material3.dynamicDarkColorScheme(this) else androidx.compose.material3.dynamicLightColorScheme(this)
            } else if (dark) GuitarDarkColors else GuitarLightColors
            MaterialTheme(colorScheme = colors, typography = GuitarTypography, shapes = GuitarShapes) {
                // A few device decoders crash on the supplied, web-reencoded MP4 before the
                // first Compose frame. Keep application startup independent from that media.
                GuitarApp(tuner, permissionUi, onRequestMic = { requestMicrophone(MicrophoneRequest.TUNER) }, onRequestCalibrationMic = { requestMicrophone(MicrophoneRequest.NOISE_CALIBRATION) }, onRepeatPermission = { requestMicrophone(microphoneRequest) }, onDismissPermission = { permissionUi = PermissionUi.NONE }, onOpenSettings = {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
                })
            }
        }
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

@Composable private fun GuitarApp(vm: TunerViewModel, permissionUi: PermissionUi, onRequestMic: () -> Unit, onRequestCalibrationMic: () -> Unit, onRepeatPermission: () -> Unit, onDismissPermission: () -> Unit, onOpenSettings: () -> Unit) {
    var tab by remember { mutableStateOf(Tab.TUNER) }
    val context = LocalContext.current
    val favorites = remember { FavoritesRepository(context) }
    val favoriteIds by favorites.ids.collectAsStateWithLifecycle(emptySet())
    val recent = remember { RecentChordsRepository(context) }
    val recentIds by recent.ids.collectAsStateWithLifecycle(emptyList())
    val settings by vm.settings.collectAsStateWithLifecycle()
    val tunerState by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var selectedChord by remember { mutableStateOf<Chord?>(null) }
    var showingEarTraining by remember { mutableStateOf(false) }
    var showingTunerOptions by remember { mutableStateOf(false) }
    var showingModes by remember { mutableStateOf(false) }
    var showingProfiles by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        if (showingEarTraining) {
            EarTrainingScreen(settings.flats, onBack = { showingEarTraining = false }, tuner = vm, onRequestMic = onRequestMic)
        } else {
            Column {
                AnimatedContent(tab, Modifier.weight(1f), label = "tab") { current ->
                    when (current) {
                        Tab.TUNER -> TunerScreen(vm, onRequestMic, onOpenTraining = { showingEarTraining = true })
                        Tab.FRETBOARD -> FretboardScreen(settings.flats, tuner = vm, onOpenTunerOptions = { showingTunerOptions = true })
                        Tab.CHORDS -> ChordsScreen(ChordCatalog.all, favoriteIds, recentIds, settings.flats, tunerState.instrumentTuning.name, tunerState.targetStrings, usesCatalogShapes(tunerState), { scope.launch { favorites.toggle(it) } }, { chord -> scope.launch { recent.opened(chord.id) }; selectedChord = chord }, { scope.launch { recent.clear() } }, onOpenTunerOptions = { showingTunerOptions = true })
                        Tab.SETTINGS -> SettingsScreen(vm, onRequestCalibrationMic)
                    }
                }
                NavigationBar { Tab.entries.forEach { item -> NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = { Icon(tabIcon(item), stringResource(tabLabel(item))) }, label = { Text(stringResource(tabLabel(item))) }) } }
            }
        }
    }
    if (showingTunerOptions) TunerOptionsDialog(
        isVoice = tunerState.instrumentTuning.id == InstrumentTunings.voice.id,
        instrumentName = tunerState.instrumentTuning.name,
        tuningPreset = tunerState.preset,
        showHeadstockChoice = tunerState.instrumentTuning.id == InstrumentTunings.standardGuitar.id,
        headstockStyle = settings.guitarHeadstockStyle,
        selectHeadstock = { style -> vm.updateSettings { current -> current.copy(guitarHeadstockStyle = style) } },
        dismiss = { showingTunerOptions = false },
        openProfiles = { showingTunerOptions = false; showingProfiles = true },
        openModes = { showingTunerOptions = false; showingModes = true }
    )
    if (showingModes) TunerSelectionDialog(
        title = stringResource(R.string.tuning_mode),
        entries = TuningPreset.entries,
        label = { stringResource(presetLabel(it)) },
        isSelected = { it == tunerState.preset },
        select = { vm.preset(it); showingModes = false },
        dismiss = { showingModes = false }
    )
    if (showingProfiles) TunerSelectionDialog(
        title = stringResource(R.string.instrument_profile),
        entries = InstrumentTunings.all,
        label = { it.name },
        isSelected = { it.id == tunerState.instrumentTuning.id },
        select = { vm.selectInstrument(it); showingProfiles = false },
        dismiss = { showingProfiles = false }
    )
    selectedChord?.let { chord -> ChordDialog(chord, settings.leftHanded, settings.flats, tunerState.instrumentTuning.name, tunerState.targetStrings, usesCatalogShapes(tunerState), onDismiss = { selectedChord = null }) }
    if (permissionUi != PermissionUi.NONE) PermissionDialog(permissionUi, onRepeatPermission, onDismissPermission, onOpenSettings)
}

private fun tabIcon(tab: Tab) = when (tab) { Tab.TUNER -> Icons.Default.Mic; Tab.FRETBOARD -> Icons.Default.MusicNote; Tab.CHORDS -> Icons.AutoMirrored.Filled.List; Tab.SETTINGS -> Icons.Default.Settings }
private fun tabLabel(tab: Tab) = when (tab) { Tab.TUNER -> R.string.tab_tuner; Tab.FRETBOARD -> R.string.tab_fretboard; Tab.CHORDS -> R.string.tab_chords; Tab.SETTINGS -> R.string.tab_settings }
private fun presetLabel(preset: TuningPreset) = when (preset) { TuningPreset.CHROMATIC -> R.string.preset_chromatic; TuningPreset.STANDARD -> R.string.preset_standard; TuningPreset.DROP_D -> R.string.preset_drop_d; TuningPreset.HALF_DOWN -> R.string.preset_half_down; TuningPreset.WHOLE_DOWN -> R.string.preset_whole_down; TuningPreset.OPEN_G -> R.string.preset_open_g; TuningPreset.OPEN_D -> R.string.preset_open_d; TuningPreset.DADGAD -> R.string.preset_dadgad; TuningPreset.CUSTOM -> R.string.preset_custom }
private fun messageLabel(message: TunerMessage) = when (message) { TunerMessage.READY -> R.string.ready; TunerMessage.STOPPED -> R.string.stopped; TunerMessage.QUIET -> R.string.quiet; TunerMessage.DETECTING -> R.string.detecting; TunerMessage.IN_TUNE -> R.string.in_tune; TunerMessage.MICROPHONE_ERROR -> R.string.mic_error }
private fun flatName(value: String, flats: Boolean) = if (!flats) value else value.replace("C#", "D♭").replace("D#", "E♭").replace("F#", "G♭").replace("G#", "A♭").replace("A#", "B♭")
private fun usesCatalogShapes(state: TunerUiState): Boolean =
    state.instrumentTuning.id == InstrumentTunings.standardGuitar.id &&
        state.capoFret == 0 && state.targetStrings == TuningPreset.STANDARD.strings

@Composable private fun PermissionDialog(state: PermissionUi, request: () -> Unit, dismiss: () -> Unit, openSettings: () -> Unit) {
    val permanent = state == PermissionUi.PERMANENTLY_DENIED
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(if (permanent) R.string.permission_settings else R.string.permission_denied)) }, text = { Text(stringResource(R.string.record_audio_rationale)) }, confirmButton = { Button(onClick = if (permanent) openSettings else request) { Text(stringResource(if (permanent) R.string.open_app_settings else R.string.request_again)) } }, dismissButton = { OutlinedButton(onClick = dismiss) { Text(stringResource(R.string.close)) } })
}

@Composable private fun TunerScreen(vm: TunerViewModel, onRequestMic: () -> Unit, onOpenTraining: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle(); val settings by vm.settings.collectAsStateWithLifecycle(); val view = LocalView.current; val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showTunerOptions by remember { mutableStateOf(false) }; var showModes by remember { mutableStateOf(false) }; var showProfiles by remember { mutableStateOf(false) }; var lastVibration by remember { mutableLongStateOf(0L) }
    val isVoice = state.instrumentTuning.id == InstrumentTunings.voice.id
    val noteColor = when {
        state.note == null -> MaterialTheme.colorScheme.onSurface
        state.cents?.let { abs(it) <= maxOf(settings.tolerance * 2.0, 10.0) } == true -> Color(0xFF3BAA69)
        else -> MaterialTheme.colorScheme.error
    }
    LaunchedEffect(Unit) { onRequestMic() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onRequestMic()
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
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        TopAppBar(title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.app_name))
                IconButton(onClick = { showTunerOptions = true }) {
                    Image(
                        painter = painterResource(R.drawable.ic_tuner_options),
                        contentDescription = stringResource(R.string.tuner_options),
                        modifier = Modifier.size(44.dp).rotate(45f),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }, actions = {
            IconButton(onClick = onOpenTraining) {
                Image(
                    painter = painterResource(R.drawable.ic_ear_training),
                    contentDescription = stringResource(R.string.ear_training),
                    modifier = Modifier.size(44.dp),
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(
                        if (state.microphoneActive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        })
        Spacer(Modifier.height(8.dp)); Text(state.note?.name ?: "—", fontSize = 68.sp, fontWeight = FontWeight.Bold, color = noteColor)
        Text(state.frequency?.let { stringResource(R.string.frequency_hz, it) } ?: stringResource(R.string.waiting_signal), style = MaterialTheme.typography.titleLarge)
        if (!state.chromaticOnly || isVoice) {
            Text(
                if (isVoice) stringResource(R.string.voice_mode)
                else state.target?.let { stringResource(R.string.string_target, it.number, it.note) } ?: stringResource(R.string.chromatic_note),
                color = MaterialTheme.colorScheme.secondary
            )
            Card(
                modifier = Modifier.fillMaxWidth().padding(start = 2.dp, top = 4.dp, end = 2.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f))
            ) {
                Column(Modifier.padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    TuningMeter(state.cents, settings.tolerance)
                    if (isVoice) VoiceNoteVisualization(state.note?.name)
                    TunerMessageAndLevel(state)
                }
            }
        } else {
            Text(stringResource(R.string.chromatic_note), color = MaterialTheme.colorScheme.secondary)
            Text(
                stringResource(messageLabel(state.message)),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(vertical = 14.dp),
                color = if (state.status == TunerStatus.QUIET || state.status == TunerStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        }
        if (!isVoice && !state.chromaticOnly) {
            val assetModifier = Modifier.fillMaxWidth().weight(1f).padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp)
            if (state.instrumentTuning.id == InstrumentTunings.standardGuitar.id && settings.guitarHeadstockStyle == GuitarHeadstockStyle.SIX_INLINE) {
                SixInlineHeadstockVisualization(state.targetStrings, state.target?.takeIf { state.note != null }, assetModifier)
            } else {
                InstrumentAssetVisualization(state.instrumentTuning, state.targetStrings, state.target?.takeIf { state.note != null }, assetModifier)
            }
        }
    }
    if (showTunerOptions) TunerOptionsDialog(
        isVoice = isVoice,
        instrumentName = state.instrumentTuning.name,
        tuningPreset = state.preset,
        showHeadstockChoice = state.instrumentTuning.id == InstrumentTunings.standardGuitar.id,
        headstockStyle = settings.guitarHeadstockStyle,
        selectHeadstock = { style -> vm.updateSettings { current -> current.copy(guitarHeadstockStyle = style) } },
        dismiss = { showTunerOptions = false },
        openProfiles = { showTunerOptions = false; showProfiles = true },
        openModes = { showTunerOptions = false; showModes = true }
    )
    if (showModes) TunerSelectionDialog(
        title = stringResource(R.string.tuning_mode),
        entries = TuningPreset.entries,
        label = { stringResource(presetLabel(it)) },
        isSelected = { it == state.preset },
        select = { vm.preset(it); showModes = false },
        dismiss = { showModes = false }
    )
    if (showProfiles) TunerSelectionDialog(
        title = stringResource(R.string.instrument_profile),
        entries = InstrumentTunings.all,
        label = { it.name },
        isSelected = { it.id == state.instrumentTuning.id },
        select = { vm.selectInstrument(it); showProfiles = false },
        dismiss = { showProfiles = false }
    )
}

@Composable private fun TunerOptionsDialog(
    isVoice: Boolean,
    instrumentName: String,
    tuningPreset: TuningPreset,
    showHeadstockChoice: Boolean,
    headstockStyle: GuitarHeadstockStyle,
    selectHeadstock: (GuitarHeadstockStyle) -> Unit,
    dismiss: () -> Unit,
    openProfiles: () -> Unit,
    openModes: () -> Unit
) = AlertDialog(
    onDismissRequest = dismiss,
    confirmButton = { Button(onClick = dismiss, shape = RoundedCornerShape(12.dp)) { Text(stringResource(R.string.done)) } },
    title = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Icon(
                    Icons.Default.Settings,
                    contentDescription = null,
                    modifier = Modifier.padding(10.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.tuner_options), style = MaterialTheme.typography.titleLarge)
        }
    },
    text = {
        TunerControlChips(
            isVoice = isVoice,
            instrumentName = instrumentName,
            tuningPreset = tuningPreset,
            showHeadstockChoice = showHeadstockChoice,
            headstockStyle = headstockStyle,
            selectHeadstock = selectHeadstock,
            openProfiles = openProfiles,
            openModes = openModes
        )
    }
)

@Composable private fun TunerControlChips(
    isVoice: Boolean,
    instrumentName: String,
    tuningPreset: TuningPreset,
    showHeadstockChoice: Boolean,
    headstockStyle: GuitarHeadstockStyle,
    selectHeadstock: (GuitarHeadstockStyle) -> Unit,
    openProfiles: () -> Unit,
    openModes: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TunerOptionButton(
            icon = Icons.Default.MusicNote,
            title = stringResource(R.string.instrument_profile),
            value = instrumentName,
            onClick = openProfiles
        )
        if (!isVoice) TunerOptionButton(
            icon = Icons.Default.Settings,
            title = stringResource(R.string.tuning_mode),
            value = stringResource(presetLabel(tuningPreset)),
            onClick = openModes
        )
        if (showHeadstockChoice) HeadstockStyleSelector(headstockStyle, selectHeadstock)
    }
}

@Composable private fun HeadstockStyleSelector(
    selected: GuitarHeadstockStyle,
    onSelected: (GuitarHeadstockStyle) -> Unit
) {
    Column {
        Text(
            stringResource(R.string.guitar_headstock),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                GuitarHeadstockStyle.CLASSIC to R.drawable.ic_headstock_classic,
                GuitarHeadstockStyle.SIX_INLINE to R.drawable.ic_headstock_six_inline
            ).forEach { (style, drawable) ->
                val isSelected = selected == style
                Card(
                    modifier = Modifier.weight(1f).height(104.dp).clickable { onSelected(style) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(
                        if (isSelected) 2.dp else 1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(drawable),
                            contentDescription = stringResource(if (style == GuitarHeadstockStyle.CLASSIC) R.string.headstock_classic else R.string.headstock_six_inline),
                            modifier = Modifier.size(82.dp),
                            contentScale = ContentScale.Fit
                        )
                    }
                }
            }
        }
    }
}

@Composable private fun TunerOptionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(modifier = Modifier.size(40.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(icon, null, Modifier.padding(9.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable private fun <T> TunerSelectionDialog(
    title: String,
    entries: List<T>,
    label: @Composable (T) -> String,
    isSelected: (T) -> Boolean,
    select: (T) -> Unit,
    dismiss: () -> Unit
) = AlertDialog(
    onDismissRequest = dismiss,
    confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.done)) } },
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entries) { entry ->
                FilterChip(
                    selected = isSelected(entry),
                    onClick = { select(entry) },
                    label = { Text(label(entry), style = MaterialTheme.typography.bodyLarge) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                )
            }
        }
    }
)

@Composable private fun VoiceNoteVisualization(note: String?) {
    val transition = rememberInfiniteTransition(label = "voice note shimmer")
    val shimmer by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1_900, easing = LinearEasing), RepeatMode.Reverse),
        label = "voice shimmer colour"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1_350), RepeatMode.Reverse),
        label = "voice note pulse"
    )
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val noteColor = lerp(primary, tertiary, shimmer)
    val glowColor = lerp(secondary, primary, shimmer)
    val description = stringResource(R.string.voice_note_hint)

    Box(
        Modifier.fillMaxWidth().height(184.dp).semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = minOf(size.width, size.height) * (0.24f + shimmer * 0.04f)
            drawCircle(glowColor.copy(alpha = 0.10f + shimmer * 0.08f), baseRadius * 1.65f, center)
            drawCircle(noteColor.copy(alpha = 0.15f), baseRadius, center)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("♪", fontSize = 136.sp, color = noteColor, modifier = Modifier.scale(pulse), lineHeight = 136.sp)
            Text(note ?: "—", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = glowColor)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable private fun TunerMessageAndLevel(state: TunerUiState) {
    Text(
        stringResource(messageLabel(state.message)),
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
        color = if (state.status == TunerStatus.QUIET || state.status == TunerStatus.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    )
    Row(
        Modifier.fillMaxWidth().padding(top = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(R.string.input_level), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        CompactInputLevel(state.rmsDbfs)
        Spacer(Modifier.width(8.dp))
        Text("${state.rmsDbfs.roundToInt()} dB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun CompactInputLevel(rmsDbfs: Double) {
    val level by animateFloatAsState(
        targetValue = ((rmsDbfs + 80.0) / 80.0).toFloat().coerceIn(0f, 1f),
        label = "input level"
    )
    val activeColor = when {
        level > .92f -> MaterialTheme.colorScheme.error
        level > .72f -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .16f)
    val thresholdColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .42f)
    val description = stringResource(R.string.input_level)
    Canvas(Modifier.width(124.dp).height(12.dp).semantics { contentDescription = description }) {
        val radius = size.height / 2f
        drawRoundRect(trackColor, Offset.Zero, size, CornerRadius(radius, radius))
        if (level > 0f) {
            drawRoundRect(activeColor, Offset.Zero, Size(size.width * level, size.height), CornerRadius(radius, radius))
        }
        drawLine(thresholdColor, Offset(size.width * .75f, 1f), Offset(size.width * .75f, size.height - 1f), 1.5f)
    }
}

@Composable private fun AudioDiagnosticsCard(state: TunerUiState, hasCalibration: Boolean, vm: TunerViewModel, onRequestCalibrationMic: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(R.string.audio_diagnostics), style = MaterialTheme.typography.titleMedium)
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onRequestCalibrationMic, enabled = !state.microphoneActive && state.noiseCalibration !is NoiseCalibrationState.Calibrating) { Text(stringResource(R.string.calibrate_noise)) }
                if (hasCalibration) OutlinedButton(vm::resetNoiseCalibration) { Text(stringResource(R.string.reset_calibration)) }
            }
        }
    }
}

@Composable private fun TuningMeter(cents: Double?, tolerance: Int) {
    val displayedPosition by animateFloatAsState(
        targetValue = meterPositionFraction(cents),
        label = "tuner needle"
    )
    val needle = when {
        cents == null -> MaterialTheme.colorScheme.onSurfaceVariant
        kotlin.math.abs(cents) <= tolerance -> Color(0xFF3BAA69)
        else -> MaterialTheme.colorScheme.error
    }
    val meterTrack = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.13f)
    val meterTicks = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    val meterLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val inTune = cents?.let { kotlin.math.abs(it) <= tolerance } == true
    val meterDescription = stringResource(R.string.meter_description, cents?.roundToInt() ?: 0)
    Canvas(Modifier.fillMaxWidth().height(184.dp).semantics { contentDescription = meterDescription }) {
        val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = meterLabelColor.toArgb()
            textSize = 12.sp.toPx()
            textAlign = android.graphics.Paint.Align.CENTER
        }
        val labelHalfWidth = labelPaint.measureText("−50") / 2f + 3.dp.toPx()
        val left = labelHalfWidth
        val right = size.width - labelHalfWidth
        val y = size.height * .38f
        val scale = (right - left) / 100f
        val middle = left + (right - left) / 2f
        val safeHalfWidth = tolerance * scale
        val trackHalfHeight = size.height * .34f
        drawRoundRect(
            meterTrack,
            Offset(left, y - trackHalfHeight),
            Size(right - left, trackHalfHeight * 2f),
            CornerRadius(trackHalfHeight, trackHalfHeight)
        )
        drawRoundRect(
            Color(0xFF3BAA69).copy(alpha = .28f),
            Offset(middle - safeHalfWidth, y - trackHalfHeight),
            Size(safeHalfWidth * 2f, trackHalfHeight * 2f),
            CornerRadius(trackHalfHeight, trackHalfHeight)
        )
        (-50..50).forEach { value ->
            if (value % 2 != 0 && value % 5 != 0) return@forEach
            val x = middle + value * scale
            val major = value % 10 == 0
            val medium = value % 5 == 0
            val tickHeight = when {
                value == 0 -> size.height * .68f
                major -> size.height * .44f
                medium -> size.height * .30f
                else -> size.height * .15f
            }
            val tickAlpha = when { value == 0 -> 1f; major -> .78f; medium -> .58f; else -> .30f }
            val tickWidth = when { value == 0 -> 2.5.dp.toPx(); major -> 1.5.dp.toPx(); else -> 1.dp.toPx() }
            drawLine(meterTicks.copy(alpha = tickAlpha), Offset(x, y - tickHeight / 2f), Offset(x, y + tickHeight / 2f), tickWidth)
        }
        if (cents != null) {
            val needleX = left + (right - left) * displayedPosition
            val needleTop = size.height * .025f
            drawLine(needle, Offset(needleX, needleTop), Offset(needleX, y + trackHalfHeight), 2.dp.toPx())
            drawCircle(needle, 3.5.dp.toPx(), Offset(needleX, needleTop))
        }
        (-50..50 step 10).forEach { value ->
            val x = middle + value * scale
            val label = when {
                value > 0 -> "+$value"
                value < 0 -> "−${-value}"
                else -> "0"
            }
            val desiredBaseline = y + trackHalfHeight + 15.dp.toPx()
            val safeBaseline = size.height - labelPaint.fontMetrics.descent - 2.dp.toPx()
            drawContext.canvas.nativeCanvas.drawText(label, x, minOf(desiredBaseline, safeBaseline), labelPaint)
        }
    }
    val readingColor = when {
        cents == null -> MaterialTheme.colorScheme.onSurfaceVariant
        inTune -> Color(0xFF3BAA69)
        else -> MaterialTheme.colorScheme.error
    }
    Row(
        modifier = Modifier.padding(top = 1.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            when {
                cents == null || inTune -> stringResource(R.string.tuned)
                cents < 0 -> stringResource(R.string.higher)
                else -> stringResource(R.string.lower)
            },
            color = readingColor,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        if (cents != null && !inTune) {
            Spacer(Modifier.width(6.dp))
            Text(
                cents.roundToInt().let { if (it > 0) "+$it" else it.toString() },
                color = readingColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** A compact, profile-aware instrument neck with guitar, inline-bass and ukulele headstocks. */
@Composable private fun InstrumentNeckVisualization(
    instrument: InstrumentTuning,
    strings: List<GuitarString>,
    detectedString: GuitarString?,
    capoFret: Int
) {
    val neckColor = Color(0xFF5C3828)
    val fretColor = Color(0xFFB8A89C)
    val idleStringColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val highlightColor = if (detectedString != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val headstockColor = MaterialTheme.colorScheme.surfaceVariant
    val capoColor = MaterialTheme.colorScheme.secondary
    val description = "${stringResource(R.string.instrument_profile)}: ${instrument.name}"
    val displayStrings = strings

    Column(Modifier.fillMaxWidth().semantics { contentDescription = description }) {
            Text(
                instrument.name,
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            Canvas(Modifier.fillMaxWidth().height(184.dp).padding(horizontal = 10.dp)) {
                if (displayStrings.isEmpty()) return@Canvas
                val width = size.width
                val height = size.height
                val centerY = height / 2f
                val neckStart = width * 0.32f
                val neckEnd = width * 0.96f
                val neckTop = height * 0.18f
                val neckBottom = height * 0.82f
                val isBass = instrument.id.startsWith("bass")
                val isUkulele = instrument.id.startsWith("ukulele")
                val headHalfHeight = when {
                    isBass -> height * 0.29f
                    isUkulele -> height * 0.23f
                    else -> height * 0.34f
                }
                val headEnd = if (isBass) width * 0.035f else width * 0.065f
                val headstock = Path().apply {
                    when {
                        isBass -> {
                            moveTo(headEnd, centerY - headHalfHeight * 0.5f)
                            cubicTo(width * 0.13f, centerY - headHalfHeight, neckStart * 0.5f, centerY - headHalfHeight * 0.72f, neckStart, neckTop)
                            lineTo(neckStart, neckBottom)
                            cubicTo(neckStart * 0.5f, centerY + headHalfHeight * 0.72f, width * 0.13f, centerY + headHalfHeight, headEnd, centerY + headHalfHeight * 0.5f)
                        }
                        isUkulele -> {
                            moveTo(headEnd, centerY - headHalfHeight * 0.7f)
                            cubicTo(width * 0.12f, centerY - headHalfHeight, neckStart * 0.58f, centerY - headHalfHeight * 0.88f, neckStart, neckTop)
                            lineTo(neckStart, neckBottom)
                            cubicTo(neckStart * 0.58f, centerY + headHalfHeight * 0.88f, width * 0.12f, centerY + headHalfHeight, headEnd, centerY + headHalfHeight * 0.7f)
                        }
                        else -> {
                            moveTo(headEnd, centerY - headHalfHeight * 0.35f)
                            cubicTo(width * 0.12f, centerY - headHalfHeight, neckStart * 0.5f, centerY - headHalfHeight * 0.9f, neckStart, neckTop)
                            lineTo(neckStart, neckBottom)
                            cubicTo(neckStart * 0.5f, centerY + headHalfHeight * 0.9f, width * 0.12f, centerY + headHalfHeight, headEnd, centerY + headHalfHeight * 0.35f)
                        }
                    }
                    close()
                }

                drawPath(headstock, headstockColor)
                drawRoundRect(
                    color = neckColor,
                    topLeft = Offset(neckStart, neckTop),
                    size = Size(neckEnd - neckStart, neckBottom - neckTop),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                // Nut and the first five frets provide a recognisable piece of the neck.
                drawLine(fretColor, Offset(neckStart, neckTop), Offset(neckStart, neckBottom), 7f)
                (1..5).forEach { fret ->
                    val x = neckStart + (neckEnd - neckStart) * fret / 5.6f
                    drawLine(fretColor.copy(alpha = 0.72f), Offset(x, neckTop), Offset(x, neckBottom), 2f)
                }

                if (isUkulele) {
                    val slotColor = neckColor.copy(alpha = 0.7f)
                    listOf(centerY - headHalfHeight * 0.42f, centerY + headHalfHeight * 0.42f).forEach { slotY ->
                        drawRoundRect(slotColor, Offset(width * 0.135f, slotY - 7f), Size(neckStart * 0.42f, 14f), CornerRadius(7f, 7f))
                    }
                }

                val stringStep = (neckBottom - neckTop) / (displayStrings.size + 1)
                displayStrings.forEachIndexed { index, string ->
                    val y = neckTop + stringStep * (index + 1)
                    val isDetected = detectedString?.number == string.number
                    val thickness = 2.5f + (displayStrings.size - index) * 0.45f
                    if (isDetected) {
                        drawLine(highlightColor.copy(alpha = 0.22f), Offset(headEnd, y), Offset(neckEnd, y), thickness + 18f)
                    }
                    drawLine(
                        color = if (isDetected) highlightColor else idleStringColor,
                        start = Offset(headEnd, y),
                        end = Offset(neckEnd, y),
                        strokeWidth = if (isDetected) thickness + 3f else thickness
                    )

                    val pegColor = if (isDetected) highlightColor else fretColor
                    val peg = when {
                        isBass -> {
                            val x = headEnd + (neckStart - headEnd) * (index + 0.9f) / (displayStrings.size + 0.8f)
                            Offset(x, centerY - headHalfHeight * 0.96f)
                        }
                        else -> {
                            val upperCount = (displayStrings.size + 1) / 2
                            val upper = index < upperCount
                            val groupIndex = if (upper) index else index - upperCount
                            val groupSize = if (upper) upperCount else displayStrings.size - upperCount
                            val x = headEnd + (neckStart - headEnd) * (groupIndex + 1f) / (groupSize + 1f)
                            Offset(x, if (upper) centerY - headHalfHeight * 0.96f else centerY + headHalfHeight * 0.96f)
                        }
                    }
                    drawLine(pegColor.copy(alpha = 0.82f), peg, Offset(peg.x, y), 3f)
                    drawCircle(pegColor, if (isBass) 7.5f else 7f, peg)
                    drawCircle(neckColor, 2.5f, peg)
                }

                if (capoFret > 0) {
                    val capoX = neckStart + (neckEnd - neckStart) * 0.18f
                    drawRoundRect(
                        color = capoColor,
                        topLeft = Offset(capoX - 5f, neckTop - 5f),
                        size = Size(10f, neckBottom - neckTop + 10f),
                        cornerRadius = CornerRadius(5f, 5f)
                    )
                }
            }
    }
}

/** High-resolution electric-guitar headstock with six inline tuning machines. */
@Composable private fun SixInlineHeadstockVisualization(
    strings: List<GuitarString>,
    detectedString: GuitarString?,
    modifier: Modifier = Modifier
) {
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.tertiary
    val badge = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .96f)
    val badgeText = MaterialTheme.colorScheme.onSurfaceVariant
    val activeBadgeText = MaterialTheme.colorScheme.onTertiary
    val transition = rememberInfiniteTransition(label = "six inline vibration")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Restart),
        label = "six inline phase"
    )
    val description = stringResource(R.string.headstock_six_inline)
    Box(modifier.fillMaxSize().semantics { contentDescription = description }) {
        Image(
            painter = painterResource(R.drawable.head_guitar_six_inline),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )
        Canvas(Modifier.fillMaxSize()) {
            if (strings.isEmpty()) return@Canvas
            val imageHeight = minOf(size.height, size.width * 1016f / 518f)
            val imageWidth = imageHeight * 518f / 1016f
            val imageLeft = (size.width - imageWidth) / 2f
            val imageTop = (size.height - imageHeight) / 2f
            fun point(x: Float, y: Float) = Offset(imageLeft + imageWidth * x, imageTop + imageHeight * y)
            val anchors = mapOf(
                6 to NeckStringAnchor(.31f, .756f, .29f, .939f),
                5 to NeckStringAnchor(.37f, .646f, .38f, .939f),
                4 to NeckStringAnchor(.42f, .524f, .47f, .939f),
                3 to NeckStringAnchor(.48f, .402f, .56f, .939f),
                2 to NeckStringAnchor(.54f, .287f, .65f, .939f),
                1 to NeckStringAnchor(.60f, .171f, .74f, .939f)
            )
            val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                textSize = minOf(imageWidth * .10f, 17.sp.toPx())
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val badgeRadius = minOf(imageWidth * .14f, 22.dp.toPx())
            strings.forEach { string ->
                val anchor = anchors[string.number] ?: return@forEach
                val peg = point(anchor.pegX, anchor.pegY)
                val nut = point(anchor.nutX, anchor.nutY)
                val end = point(anchor.nutX, .995f)
                val active = detectedString?.number == string.number
                val amplitude = if (active) imageWidth * .028f else 0f
                val stringPath = Path().apply {
                    moveTo(peg.x, peg.y)
                    repeat(30) { step ->
                        val progress = (step + 1) / 30f
                        val base = if (progress <= .72f) {
                            val part = progress / .72f
                            Offset(peg.x + (nut.x - peg.x) * part, peg.y + (nut.y - peg.y) * part)
                        } else {
                            val part = (progress - .72f) / .28f
                            Offset(nut.x + (end.x - nut.x) * part, nut.y + (end.y - nut.y) * part)
                        }
                        val envelope = sin((progress * PI).toDouble()).toFloat()
                        val vibration = amplitude * sin((phase + progress * PI.toFloat() * 9f).toDouble()).toFloat() * envelope
                        lineTo(base.x + vibration, base.y)
                    }
                }
                if (active) drawPath(stringPath, accent.copy(alpha = .27f), style = androidx.compose.ui.graphics.drawscope.Stroke(11.dp.toPx()))
                drawPath(stringPath, if (active) accent else idle.copy(alpha = .48f), style = androidx.compose.ui.graphics.drawscope.Stroke(if (active) 3.dp.toPx() else 1.dp.toPx()))
                if (active) drawCircle(accent.copy(alpha = .28f), badgeRadius * .88f, peg)

                val labelX = (imageLeft + imageWidth + badgeRadius * 1.35f).coerceAtMost(size.width - badgeRadius)
                val labelCenter = Offset(labelX, peg.y)
                drawCircle(if (active) accent else badge, badgeRadius, labelCenter)
                labelPaint.color = (if (active) activeBadgeText else badgeText).toArgb()
                val baseline = labelCenter.y - (labelPaint.fontMetrics.ascent + labelPaint.fontMetrics.descent) / 2f
                drawContext.canvas.nativeCanvas.drawText(string.note, labelCenter.x, baseline, labelPaint)
            }
        }
    }
}

/** Photo-based headstock with a live overlay for the currently closest string. */
@Composable private fun InstrumentAssetVisualization(
    instrument: InstrumentTuning,
    strings: List<GuitarString>,
    detectedString: GuitarString?,
    modifier: Modifier = Modifier
) {
    // The view model receives this list in physical string order (number N down to 1).
    // It must not be re-sorted by MIDI or frequency: Ukulele G4-C4-E4-A4 is re-entrant.
    val displayStrings = strings
    val activeNumber = detectedString?.number
    val accent = MaterialTheme.colorScheme.tertiary
    val idle = MaterialTheme.colorScheme.onSurfaceVariant
    val noteBadge = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f)
    val noteBadgeText = MaterialTheme.colorScheme.onSurfaceVariant
    val activeNoteBadgeText = MaterialTheme.colorScheme.onTertiary
    val description = "${stringResource(R.string.instrument_profile)}: ${instrument.name}"
    val transition = rememberInfiniteTransition(label = "string vibration")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(tween(480, easing = LinearEasing), RepeatMode.Restart),
        label = "string vibration phase"
    )

    Column(modifier.fillMaxSize().semantics { contentDescription = description }) {
        Box(Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(neckAssetFor(instrument)),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
            Canvas(Modifier.fillMaxSize()) {
                if (displayStrings.isEmpty()) return@Canvas
                runCatching {
                // Headstock assets are deterministically cropped from the original 1024×1536
                // photos. Convert historical anchor positions so overlays remain attached to
                // their real pegs and strings after the crop.
                val cropHeight = if (instrument.id.startsWith("ukulele")) 950f else 1070f
                val assetWidth = minOf(size.width, size.height * 1024f / cropHeight)
                val assetLeft = (size.width - assetWidth) / 2f
                fun assetPoint(x: Float, y: Float) = Offset(assetLeft + assetWidth * x, size.height * y)
                fun croppedY(originalY: Float) = ((originalY * 1536f - 80f) / cropHeight).coerceIn(0f, 1f)
                val anchors = if (instrument.id.startsWith("ukulele")) {
                    displayStrings.map { string -> ukuleleStringAnchors.getValue(string.number) }
                } else {
                    neckStringAnchors(instrument, displayStrings.size)
                }
                val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = assetWidth * 0.075f
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                val labelRadius = assetWidth * 0.102f

                displayStrings.zip(anchors).forEach { (string, anchor) ->
                    val active = string.number == activeNumber
                    val start = assetPoint(anchor.pegX, croppedY(anchor.pegY))
                    val nut = assetPoint(anchor.nutX, croppedY(anchor.nutY))
                    val end = assetPoint(anchor.nutX, 0.985f)
                    val amplitude = if (active) assetWidth * 0.018f else 0f
                    val path = Path().apply {
                        moveTo(start.x, start.y)
                        repeat(30) { step ->
                            val progress = (step + 1) / 30f
                            // Follow the peg → nut path embedded in the image, then continue
                            // vertically along the fretboard. This prevents a straight overlay
                            // from cutting across the photographed strings.
                            val base = if (progress <= .70f) {
                                val part = progress / .70f
                                Offset(start.x + (nut.x - start.x) * part, start.y + (nut.y - start.y) * part)
                            } else {
                                val part = (progress - .70f) / .30f
                                Offset(nut.x + (end.x - nut.x) * part, nut.y + (end.y - nut.y) * part)
                            }
                            val envelope = sin((progress * PI).toDouble()).toFloat()
                            val offset = amplitude * sin((phase + progress * PI.toFloat() * 9f).toDouble()).toFloat() * envelope
                            lineTo(base.x + offset, base.y)
                        }
                    }
                    if (active) {
                        drawPath(path, accent.copy(alpha = 0.25f), style = androidx.compose.ui.graphics.drawscope.Stroke(assetWidth * 0.052f))
                        drawCircle(accent.copy(alpha = 0.30f), assetWidth * 0.105f, start)
                    }
                    drawPath(
                        path,
                        if (active) accent else idle.copy(alpha = 0.72f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(if (active) assetWidth * 0.018f else assetWidth * 0.009f)
                    )

                    val labelOnLeft = anchor.pegX < .5f
                    val rawLabelX = if (labelOnLeft) assetLeft - labelRadius * 1.24f else assetLeft + assetWidth + labelRadius * 1.24f
                    val labelCenter = Offset(rawLabelX.coerceIn(labelRadius, size.width - labelRadius), start.y)
                    drawCircle(if (active) accent else noteBadge, labelRadius, labelCenter)
                    labelPaint.color = (if (active) activeNoteBadgeText else noteBadgeText).toArgb()
                    val baseline = labelCenter.y - (labelPaint.fontMetrics.ascent + labelPaint.fontMetrics.descent) / 2f
                    drawContext.canvas.nativeCanvas.drawText(string.note, labelCenter.x, baseline, labelPaint)
                }
                }
            }
        }
    }
}

private data class NeckStringAnchor(val pegX: Float, val pegY: Float, val nutX: Float, val nutY: Float = .71f)

/** The photo's peg layout is asymmetric; key every overlay to its physical string number. */
private val ukuleleStringAnchors = mapOf(
    4 to NeckStringAnchor(.39f, .42f, .41f, .64f), // G4, fourth string
    3 to NeckStringAnchor(.39f, .24f, .47f, .64f), // C4, third string, upper-left peg
    2 to NeckStringAnchor(.61f, .24f, .53f, .64f), // E4
    1 to NeckStringAnchor(.61f, .42f, .59f, .64f)  // A4
)

private fun neckAssetFor(instrument: InstrumentTuning): Int = when {
    instrument.id.contains("eight") -> R.drawable.head_guitar_eight
    instrument.id.contains("seven") -> R.drawable.head_guitar_seven
    instrument.id.contains("bass-five") -> R.drawable.head_bass_five
    instrument.id.startsWith("bass") -> R.drawable.head_bass_four
    instrument.id.startsWith("ukulele") -> R.drawable.head_ukulele
    else -> R.drawable.head_guitar_standard
}

/**
 * Coordinates follow physical string order (number N down to 1), not pitch order. They are
 * measured against each transparent 2:3 asset, so every text label belongs to its real tuning peg.
 */
private fun neckStringAnchors(instrument: InstrumentTuning, count: Int): List<NeckStringAnchor> = when {
    instrument.id.contains("eight") -> listOf(
        NeckStringAnchor(.36f, .57f, .35f), NeckStringAnchor(.36f, .46f, .39f),
        NeckStringAnchor(.36f, .35f, .43f), NeckStringAnchor(.36f, .24f, .47f),
        NeckStringAnchor(.64f, .24f, .53f), NeckStringAnchor(.64f, .35f, .57f),
        NeckStringAnchor(.64f, .46f, .61f), NeckStringAnchor(.64f, .57f, .65f)
    )
    instrument.id.contains("seven") -> listOf(
        NeckStringAnchor(.35f, .60f, .35f), NeckStringAnchor(.35f, .47f, .40f),
        NeckStringAnchor(.35f, .34f, .45f), NeckStringAnchor(.35f, .21f, .50f),
        NeckStringAnchor(.65f, .23f, .55f), NeckStringAnchor(.65f, .35f, .60f),
        NeckStringAnchor(.65f, .48f, .65f)
    )
    instrument.id.contains("bass-five") -> listOf(
        NeckStringAnchor(.34f, .67f, .37f), NeckStringAnchor(.34f, .55f, .44f),
        NeckStringAnchor(.34f, .43f, .51f), NeckStringAnchor(.34f, .31f, .58f),
        NeckStringAnchor(.34f, .19f, .65f)
    )
    instrument.id.startsWith("bass") -> listOf(
        NeckStringAnchor(.38f, .59f, .40f), NeckStringAnchor(.38f, .46f, .47f),
        NeckStringAnchor(.38f, .33f, .54f), NeckStringAnchor(.38f, .20f, .61f)
    )
    instrument.id.startsWith("ukulele") -> ukuleleStringAnchors.values.toList()
    count == 6 -> listOf(
        NeckStringAnchor(.38f, .56f, .39f), NeckStringAnchor(.38f, .42f, .45f),
        NeckStringAnchor(.38f, .27f, .51f), NeckStringAnchor(.64f, .27f, .55f),
        NeckStringAnchor(.64f, .42f, .61f), NeckStringAnchor(.64f, .56f, .67f)
    )
    else -> List(count) { index ->
        NeckStringAnchor(.38f, .22f + index * .11f, .36f + index * (.28f / (count - 1).coerceAtLeast(1)))
    }
}

private enum class ChordSort { ROOT, TYPE }
@Composable private fun ChordsScreen(chords: List<Chord>, favoriteIds: Set<String>, recentIds: List<String>, flats: Boolean, instrumentName: String, strings: List<GuitarString>, useCatalogShapes: Boolean, toggleFavorite: (String) -> Unit, select: (Chord) -> Unit, clearHistory: () -> Unit, onOpenTunerOptions: () -> Unit) {
    var query by remember { mutableStateOf("") }; var root by remember { mutableStateOf<String?>(null) }; var sort by remember { mutableStateOf(ChordSort.ROOT) }
    var showingFavorites by remember { mutableStateOf(false) }
    val filtered = chords.filter { chord ->
        val display = flatName(chord.displayName, flats); val notes = chord.notes.map { flatName(it, flats) }
        (query.isBlank() || display.contains(query, true) || notes.any { it.contains(query, true) }) && (root == null || chord.root == root)
    }.sortedWith(when (sort) { ChordSort.ROOT -> compareBy<Chord> { it.root }.thenBy { it.suffix }; ChordSort.TYPE -> compareBy { it.suffix } })
    val displayed = if (query.isBlank() && root == null && recentIds.isNotEmpty()) recentIds.mapNotNull { id -> filtered.firstOrNull { it.id == id } } + filtered.filterNot { chord -> chord.id in recentIds } else filtered
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.tab_chords))
                IconButton(onClick = onOpenTunerOptions) {
                    Image(
                        painter = painterResource(R.drawable.ic_tuner_options),
                        contentDescription = stringResource(R.string.tuner_options),
                        modifier = Modifier.size(44.dp).rotate(45f),
                        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }, actions = {
            IconButton({ showingFavorites = true }) { Icon(Icons.Default.Favorite, stringResource(R.string.tab_favorites)) }
        })
        Column(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.chord_shapes_for, instrumentName, strings.joinToString(" ") { it.note }), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.search_chords)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { items(listOf("C","C#","D","D#","E","F","F#","G","G#","A","A#","B")) { item -> FilterChip(root == item, { root = if (root == item) null else item }, { Text(flatName(item, flats)) }) } }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { items(ChordSort.entries) { item -> FilterChip(sort == item, { sort = item }, { Text(stringResource(when(item) { ChordSort.ROOT -> R.string.sort_root; ChordSort.TYPE -> R.string.sort_type })) }) } }
        if (recentIds.isNotEmpty() && query.isBlank() && root == null) Row(verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.recent_chords), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge); OutlinedButton(clearHistory) { Text(stringResource(R.string.clear)) } }
        if (displayed.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) { Text(stringResource(R.string.no_chords)) } else LazyColumn(Modifier.weight(1f)) { items(displayed, key = { it.id }) { chord ->
            Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { select(chord) }) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(flatName(chord.displayName, flats), style = MaterialTheme.typography.titleLarge); Text(chord.notes.joinToString(" · ") { flatName(it, flats) }) }; IconButton({ toggleFavorite(chord.id) }) { Icon(if (chord.id in favoriteIds) Icons.Default.Favorite else Icons.Default.FavoriteBorder, stringResource(if (chord.id in favoriteIds) R.string.remove_favorite else R.string.add_favorite)) } } }
        } }
        }
    }
    if (showingFavorites) FavoriteChordsDialog(
        chords = chords.filter { it.id in favoriteIds },
        flats = flats,
        onSelect = { chord -> showingFavorites = false; select(chord) },
        onDismiss = { showingFavorites = false }
    )
}

@Composable private fun FavoriteChordsDialog(chords: List<Chord>, flats: Boolean, onSelect: (Chord) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { Button(onDismiss) { Text(stringResource(R.string.close)) } },
        title = { Text(stringResource(R.string.tab_favorites)) },
        text = {
            if (chords.isEmpty()) Text(stringResource(R.string.no_favorites)) else LazyColumn(Modifier.height(340.dp)) {
                items(chords, key = { it.id }) { chord ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { onSelect(chord) }) {
                        Column(Modifier.padding(12.dp)) {
                            Text(flatName(chord.displayName, flats), style = MaterialTheme.typography.titleMedium)
                            Text(chord.notes.joinToString(" · ") { flatName(it, flats) }, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    )
}

@Composable private fun ChordDialog(chord: Chord, leftHanded: Boolean, flats: Boolean, instrumentName: String, strings: List<GuitarString>, useCatalogShapes: Boolean, onDismiss: () -> Unit) {
    val generated = remember(chord, strings) { InstrumentChordVoicing.lowPosition(chord, strings) }
    val positions = if (useCatalogShapes) chord.positions.map { position -> DiagramPosition(position.baseFret, position.frets, position.fingers, position.barre) } else generated?.let { listOf(DiagramPosition(it.baseFret, it.frets)) }.orEmpty()
    var variant by remember(chord, strings, useCatalogShapes) { mutableIntStateOf(0) }
    AlertDialog(onDismissRequest = onDismiss, confirmButton = { Button(onDismiss) { Text(stringResource(R.string.close)) } }, title = { Text(flatName(chord.displayName, flats)) }, text = { Column { if (positions.size > 1) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(positions.indices.toList()) { index -> FilterChip(variant == index, { variant = index }, { Text((index + 1).toString()) }) } }; positions.getOrNull(variant)?.let { ChordDiagram(chord.displayName, it, leftHanded) } ?: Text(stringResource(R.string.chord_shape_unavailable)); Text(stringResource(R.string.notes, chord.notes.joinToString(" · ") { flatName(it, flats) })); Text(if (useCatalogShapes) stringResource(R.string.chord_description) else stringResource(R.string.chord_description_for_instrument, instrumentName)); if (useCatalogShapes) Text(stringResource(R.string.finger_legend), fontSize = 12.sp) } })
}

private data class DiagramPosition(val baseFret: Int, val frets: List<Int>, val fingers: List<Int> = List(frets.size) { 0 }, val barre: Barre? = null)
@Composable private fun ChordDiagram(name: String, position: DiagramPosition, leftHanded: Boolean) {
    val dot = MaterialTheme.colorScheme.primary; val paint = remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 24f; textAlign = android.graphics.Paint.Align.CENTER } }; val fretText = stringResource(R.string.fret_label, position.baseFret)
    val diagramDescription = stringResource(R.string.diagram_description, name)
    Canvas(Modifier.fillMaxWidth().height(230.dp).padding(20.dp).semantics { contentDescription = diagramDescription }) {
        val indices = if (leftHanded) position.frets.indices.reversed().toList() else position.frets.indices.toList(); val left = 34f; val right = size.width - 18f; val top = 34f; val bottom = size.height - 18f; val fretHeight = (bottom - top) / 5f; val stringStep = if (indices.size > 1) (right - left) / (indices.size - 1) else 0f
        (0..5).forEach { fret -> drawLine(Color.Gray, Offset(left, top + fret * fretHeight), Offset(right, top + fret * fretHeight), if (fret == 0 && position.baseFret == 1) 5f else 2f) }
        indices.forEachIndexed { drawIndex, source -> val x = left + drawIndex * stringStep; drawLine(Color.Gray, Offset(x, top), Offset(x, bottom), 2f); when (val fret = position.frets[source]) { -1 -> { drawLine(Color.Red, Offset(x - 7, 10f), Offset(x + 7, 24f), 3f); drawLine(Color.Red, Offset(x + 7, 10f), Offset(x - 7, 24f), 3f) }; 0 -> drawCircle(Color(0xFF3BAA69), 6f, Offset(x, 17f)); else -> { val y = top + (fret - .5f) * fretHeight; drawCircle(dot, 12f, Offset(x, y)); if (position.fingers[source] > 0) drawContext.canvas.nativeCanvas.drawText(position.fingers[source].toString(), x, y + 8f, paint) } } }
        position.barre?.let { bar -> val first = indices.indexOf(bar.firstString); val last = indices.indexOf(bar.lastString); if (first >= 0 && last >= 0) { val y = top + (bar.fret - .5f) * fretHeight; val x = left + minOf(first,last) * stringStep - 10f; drawRoundRect(color = dot, topLeft = Offset(x, y - 10f), size = Size(maxOf(first,last) * stringStep - minOf(first,last) * stringStep + 20f, 20f), cornerRadius = CornerRadius(10f, 10f)) } }
        if (position.baseFret > 1) drawContext.canvas.nativeCanvas.drawText(fretText, 11f, top + fretHeight, paint)
    }
}

@Preview(name = "Open and barre chord diagrams", showBackground = true, heightDp = 1500)
@Composable private fun ChordDiagramPreview() {
    val examples = listOf(
        "e-major" to false,
        "f-major" to false,
        "c-major" to false,
        "a-m" to false,
        "c-major" to true,
        "f-major" to true
    )
    MaterialTheme {
        Column {
            examples.forEachIndexed { index, (id, leftHanded) ->
                val chord = ChordCatalog.all.first { it.id == id }
                val position = when (index) {
                    2 -> chord.positions.last() // C major E-shape at the eighth fret.
                    else -> chord.positions.first()
                }
                ChordDiagram(
                    chord.displayName,
                    DiagramPosition(position.baseFret, position.frets, position.fingers, position.barre),
                    leftHanded
                )
            }
        }
    }
}

@Composable private fun SettingsScreen(vm: TunerViewModel, onRequestCalibrationMic: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle(); val context = LocalContext.current
    val tunerState by vm.state.collectAsStateWithLifecycle()
    var showTunerOptions by remember { mutableStateOf(false) }; var showModes by remember { mutableStateOf(false) }; var showProfiles by remember { mutableStateOf(false) }
    var showCustomTunings by remember { mutableStateOf(false) }; var showAudioDiagnostics by remember { mutableStateOf(false) }
    DisposableEffect(vm) { onDispose { vm.cancelNoiseCalibration() } }
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { TopAppBar(title = { Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold) }) }
        item {
            SettingsSection(stringResource(R.string.settings_section_tuning), Icons.Default.MusicNote) {
                TunerOptionButton(
                    icon = Icons.Default.Settings,
                    title = stringResource(R.string.tuner_options),
                    value = "${tunerState.instrumentTuning.name} · ${stringResource(presetLabel(tunerState.preset))}",
                    onClick = { showTunerOptions = true }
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
                SettingsActionButton(Icons.Default.MusicNote, R.string.custom_tunings) { showCustomTunings = true }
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
    if (showCustomTunings) CustomTuningsDialog(CustomTuningRepository(context), vm::selectInstrument) { showCustomTunings = false }
    if (showTunerOptions) TunerOptionsDialog(
        isVoice = tunerState.instrumentTuning.id == InstrumentTunings.voice.id,
        instrumentName = tunerState.instrumentTuning.name,
        tuningPreset = tunerState.preset,
        showHeadstockChoice = tunerState.instrumentTuning.id == InstrumentTunings.standardGuitar.id,
        headstockStyle = settings.guitarHeadstockStyle,
        selectHeadstock = { style -> vm.updateSettings { current -> current.copy(guitarHeadstockStyle = style) } },
        dismiss = { showTunerOptions = false },
        openProfiles = { showTunerOptions = false; showProfiles = true },
        openModes = { showTunerOptions = false; showModes = true }
    )
    if (showModes) TunerSelectionDialog(
        title = stringResource(R.string.tuning_mode),
        entries = TuningPreset.entries,
        label = { stringResource(presetLabel(it)) },
        isSelected = { it == tunerState.preset },
        select = { vm.preset(it); showModes = false },
        dismiss = { showModes = false }
    )
    if (showProfiles) TunerSelectionDialog(
        title = stringResource(R.string.instrument_profile),
        entries = InstrumentTunings.all,
        label = { it.name },
        isSelected = { it.id == tunerState.instrumentTuning.id },
        select = { vm.selectInstrument(it); showProfiles = false },
        dismiss = { showProfiles = false }
    )
    if (showAudioDiagnostics) AlertDialog(
        onDismissRequest = { showAudioDiagnostics = false },
        title = { Text(stringResource(R.string.audio_diagnostics)) },
        text = { AudioDiagnosticsCard(tunerState, settings.calibratedNoiseFloorDbfs != null, vm, onRequestCalibrationMic) },
        confirmButton = { Button({ showAudioDiagnostics = false }) { Text(stringResource(R.string.done)) } }
    )
}
@Composable private fun CustomTuningsDialog(repository: CustomTuningRepository, apply: (com.example.guitartunerchords.core.music.InstrumentTuning) -> Unit, dismiss: () -> Unit) {
    val tunings by repository.tunings.collectAsStateWithLifecycle(emptyList()); val defaultId by repository.defaultId.collectAsStateWithLifecycle(null); val scope = rememberCoroutineScope(); var name by remember { mutableStateOf("") }; var notes by remember { mutableStateOf("E2 A2 D3 G3 B3 E4") }; var editingId by remember { mutableStateOf<String?>(null) }; var error by remember { mutableStateOf(false) }; var deleteId by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = dismiss, title = { Text(stringResource(R.string.custom_tunings)) }, confirmButton = { Button(dismiss) { Text(stringResource(R.string.done)) } }, text = { Column(Modifier.verticalScroll(rememberScrollState())) { OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.tuning_name)) }); OutlinedTextField(notes, { notes = it }, label = { Text(stringResource(R.string.tuning_notes)) }); Button({ scope.launch { runCatching { repository.save(editingId, name, notes) }.onSuccess { name = ""; editingId = null }.onFailure { error = true } } }) { Text(stringResource(R.string.save_tuning)) }; if (error) Text(stringResource(R.string.invalid_tuning), color = MaterialTheme.colorScheme.error); tunings.forEach { tuning -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(if (tuning.id == defaultId) "${tuning.name} ★" else tuning.name, Modifier.weight(1f)); TextButton({ apply(tuning); dismiss() }) { Text(stringResource(R.string.apply)) }; TextButton({ scope.launch { repository.setDefault(tuning.id) } }) { Text(stringResource(R.string.default_tuning)) }; TextButton({ scope.launch { repository.duplicate(tuning) } }) { Text(stringResource(R.string.duplicate)) }; TextButton({ editingId = tuning.id; name = tuning.name; notes = repository.notesText(tuning) }) { Text(stringResource(R.string.edit)) }; TextButton({ deleteId = tuning.id }) { Text(stringResource(R.string.delete)) } } } } })
    deleteId?.let { id -> AlertDialog(onDismissRequest = { deleteId = null }, title = { Text(stringResource(R.string.delete_tuning)) }, text = { Text(stringResource(R.string.delete_tuning_confirm)) }, confirmButton = { Button({ scope.launch { repository.delete(id) }; deleteId = null }) { Text(stringResource(R.string.delete)) } }, dismissButton = { OutlinedButton({ deleteId = null }) { Text(stringResource(R.string.close)) } }) }
}
@Composable private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .72f))
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(36.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(icon, null, Modifier.padding(8.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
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
        modifier = Modifier.fillMaxWidth().clickable { onChange(!selected) }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(stringResource(label), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(12.dp))
        Switch(checked = selected, onCheckedChange = null)
    }
}

@Composable private fun SettingsActionButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(icon, null, Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(label), Modifier.weight(1f), textAlign = TextAlign.Start)
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(18.dp))
    }
}
