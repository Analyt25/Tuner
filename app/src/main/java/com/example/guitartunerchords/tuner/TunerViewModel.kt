package com.example.guitartunerchords.tuner

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.guitartunerchords.audio.AndroidAudioRecorder
import com.example.guitartunerchords.audio.AudioCaptureConfig
import com.example.guitartunerchords.audio.AndroidNoiseFloorCalibrator
import com.example.guitartunerchords.audio.AudioRecorder
import com.example.guitartunerchords.audio.StringTonePlayer
import com.example.guitartunerchords.core.music.GuitarString
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.Note
import com.example.guitartunerchords.core.music.NoteCalculator
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.core.music.nearestString
import com.example.guitartunerchords.core.music.stringsWithCapo
import com.example.guitartunerchords.core.music.toGuitarStrings
import com.example.guitartunerchords.data.AppSettings
import com.example.guitartunerchords.data.CustomTuningRepository
import com.example.guitartunerchords.data.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class TunerStatus { IDLE, LISTENING, QUIET, DETECTING, IN_TUNE, ERROR }
enum class TunerMessage { READY, STOPPED, QUIET, DETECTING, IN_TUNE, MICROPHONE_ERROR }
sealed interface NoiseCalibrationState {
    data object Idle : NoiseCalibrationState
    data class Calibrating(val progress: Float) : NoiseCalibrationState
    data class Success(val noiseFloorDbfs: Double) : NoiseCalibrationState
    data object Error : NoiseCalibrationState
}
data class TunerUiState(
    val status: TunerStatus = TunerStatus.IDLE,
    val note: Note? = null,
    val frequency: Double? = null,
    val cents: Double? = null,
    val target: GuitarString? = null,
    val level: Double = 0.0,
    val preset: TuningPreset = TuningPreset.STANDARD,
    val instrumentTuning: InstrumentTuning = InstrumentTunings.standardGuitar,
    val baseStrings: List<GuitarString> = TuningPreset.STANDARD.strings,
    val targetStrings: List<GuitarString> = TuningPreset.STANDARD.strings,
    val capoFret: Int = 0,
    val manualString: GuitarString? = null,
    val playingReference: Boolean = false,
    val playbackError: Boolean = false,
    /** Pure note-recognition mode has no instrument target or neck visualisation. */
    val chromaticOnly: Boolean = false,
    val microphoneActive: Boolean = false,
    val message: TunerMessage = TunerMessage.READY,
    val rmsDbfs: Double = -240.0,
    val noiseFloorDbfs: Double = -70.0,
    val snrDb: Double = 0.0,
    val gateDbfs: Double = -84.0,
    val confidence: Double = 0.0,
    val clippingPercent: Double = 0.0,
    val diagnostics: com.example.guitartunerchords.audio.AudioDiagnostics? = null,
    val noiseCalibration: NoiseCalibrationState = NoiseCalibrationState.Idle
) {
    // A user-defined tuning has a different profile ID but the same physical headstock.
    internal val canChooseHeadstock: Boolean
        get() = !chromaticOnly && targetStrings.size in 6..8

    internal fun withInstrument(tuning: InstrumentTuning): TunerUiState {
        val mode = when {
            tuning.isChromatic -> TuningPreset.CHROMATIC
            tuning.isUserCreated -> TuningPreset.CUSTOM
            else -> TuningPreset.STANDARD
        }
        return retuned(tuning, mode, tuning.toGuitarStrings())
    }

    internal fun withPreset(mode: TuningPreset): TunerUiState = when (mode) {
        TuningPreset.CUSTOM -> this // The picker supplies the actual tuning via withInstrument.
        // Keep the sounding strings available to the fretboard and chord diagrams.
        TuningPreset.CHROMATIC -> retuned(instrumentTuning, mode, baseStrings)
        TuningPreset.STANDARD -> withInstrument(instrumentTuning)
        else -> retuned(InstrumentTunings.standardGuitar, mode, mode.strings)
    }

    private fun retuned(tuning: InstrumentTuning, mode: TuningPreset, base: List<GuitarString>) =
        copy(
            instrumentTuning = tuning, preset = mode, chromaticOnly = mode == TuningPreset.CHROMATIC,
            baseStrings = base, targetStrings = stringsWithCapo(base, capoFret), manualString = null
        ).withoutSignal()

    internal fun withoutSignal(): TunerUiState = copy(
        note = null, frequency = null, cents = null, target = manualString, confidence = 0.0, level = 0.0,
        status = if (microphoneActive) TunerStatus.LISTENING else status,
        message = if (microphoneActive) TunerMessage.READY else message
    )

    internal fun targetFor(frequency: Double, a4: Double): GuitarString? {
        manualString?.let { return it }
        if (chromaticOnly) return null
        return target?.takeIf { abs(NoteCalculator.cents(frequency, it.frequency(a4))) < 35 }
            ?: nearestString(frequency, targetStrings, a4)
    }
}

class TunerViewModel @JvmOverloads constructor(
    application: Application,
    private val recorderFactory: (Context, () -> AudioCaptureConfig) -> AudioRecorder = { context, config -> AndroidAudioRecorder(context, config = config) }
) : AndroidViewModel(application) {
    private val settingsRepository = SettingsRepository(application)
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())
    private val _state = MutableStateFlow(TunerUiState())
    val state: StateFlow<TunerUiState> = _state.asStateFlow()
    private val frequencies = ArrayDeque<Double>()
    private var consecutiveMeasurements = 0
    private var signalVersion = 0
    private var signalTimeout: kotlinx.coroutines.Job? = null
    private var calibrationJob: kotlinx.coroutines.Job? = null
    private var tuningChosen = false
    private val referencePlayer = StringTonePlayer(viewModelScope)
    private var ignoreAudioUntil = 0L
    private val capture = TunerCaptureController(
        scope = viewModelScope,
        measurements = { recorderFactory(getApplication()) {
            val current = settings.value
            AudioCaptureConfig(current.sensitivity, current.calibratedNoiseFloorDbfs, current.audioProfile, current.agcEnabled)
        }.measurements() },
        onMeasurement = ::onMeasurement,
        onError = { clearMeasurement(TunerStatus.ERROR, TunerMessage.MICROPHONE_ERROR) }
    )

    init {
        viewModelScope.launch {
            val saved = try {
                CustomTuningRepository(application).defaultTuning()
            } catch (_: IOException) {
                null
            }
            if (saved != null && !tuningChosen) selectInstrument(saved)
        }
    }

    fun start() {
        if (capture.isRunning) return
        // The returning tuner can enter composition before the outgoing settings tab disposes.
        cancelNoiseCalibration()
        clearMeasurement(TunerStatus.LISTENING, TunerMessage.READY)
        capture.start()
    }
    fun stop() {
        stopReference()
        cancelNoiseCalibration()
        capture.stop()
        clearMeasurement(TunerStatus.IDLE, TunerMessage.STOPPED)
    }

    private fun onMeasurement(measurement: com.example.guitartunerchords.audio.AudioMeasurement) {
        // Never feed speaker playback or the trailing samples of its DSP window to the meter.
        if (_state.value.playingReference || android.os.SystemClock.elapsedRealtime() < ignoreAudioUntil) return
        signalTimeout?.cancel()
        val currentSettings = settings.value
        if (measurement.recording && !_state.value.microphoneActive) _state.value = _state.value.copy(microphoneActive = true, status = TunerStatus.LISTENING)
        val audible = measurement.gate?.accepted ?: (measurement.rms >= currentSettings.microphoneThreshold)
        // Unpitched sounds also drive the input meter. Clear it if the recorder stalls.
        if (audible) scheduleSignalTimeout()
        if (!audible || measurement.pitch == null) {
            frequencies.clear()
            consecutiveMeasurements = 0
            _state.value = enrich(_state.value.copy(
                status = TunerStatus.QUIET, note = null, frequency = null, cents = null, target = null,
                level = if (audible) measurement.rms else 0.0, message = TunerMessage.QUIET
            ), measurement)
            return
        }
        frequencies.addLast(measurement.pitch.frequency)
        if (frequencies.size > 5) frequencies.removeFirst()
        if (frequencies.size < 3) { consecutiveMeasurements++; _state.value = enrich(_state.value.copy(status = TunerStatus.LISTENING, level = measurement.rms), measurement); return }
        val frequency = frequencies.sorted()[frequencies.size / 2]
        val note = NoteCalculator.fromFrequency(frequency, currentSettings.a4, currentSettings.flats) ?: return
        val target = _state.value.targetFor(frequency, currentSettings.a4)
        val cents = target?.let { NoteCalculator.cents(frequency, it.frequency(currentSettings.a4)) } ?: NoteCalculator.cents(frequency, note.frequency)
        consecutiveMeasurements++
        val inTune = consecutiveMeasurements >= 3 && (target != null || _state.value.chromaticOnly) &&
            abs(cents) <= currentSettings.tolerance
        _state.value = enrich(_state.value.copy(status = if (inTune) TunerStatus.IN_TUNE else TunerStatus.DETECTING, note = note, frequency = frequency, cents = cents, target = target, level = measurement.rms, message = if (inTune) TunerMessage.IN_TUNE else TunerMessage.DETECTING), measurement)
    }

    private fun scheduleSignalTimeout() {
        val version = ++signalVersion
        signalTimeout = viewModelScope.launch {
            delay(1_200)
            if (version == signalVersion && capture.isRunning) {
                frequencies.clear(); consecutiveMeasurements = 0
                _state.value = _state.value.copy(status = TunerStatus.QUIET, note = null, frequency = null, cents = null, target = null, level = 0.0, confidence = 0.0, message = TunerMessage.QUIET)
            }
        }
    }

    private fun resetSignalHistory() {
        signalVersion++
        signalTimeout?.cancel()
        frequencies.clear(); consecutiveMeasurements = 0
    }

    private fun clearMeasurement(status: TunerStatus, message: TunerMessage) {
        resetSignalHistory()
        _state.value = _state.value.copy(status = status, note = null, frequency = null, cents = null, target = null, level = 0.0, microphoneActive = false, message = message)
    }
    /** Runs a separate pitch-free session. It is deliberately never concurrent with tuner capture. */
    fun beginNoiseCalibration() {
        if (calibrationJob?.isActive == true) return
        if (capture.isRunning) {
            _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Error)
            return
        }
        _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Calibrating(0f))
        calibrationJob = viewModelScope.launch {
            try {
                val current = settings.value
                val floor = AndroidNoiseFloorCalibrator(getApplication()).calibrate(
                    AudioCaptureConfig(current.sensitivity, null, current.audioProfile, current.agcEnabled)
                ) { progress ->
                    _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Calibrating(progress))
                }
                settingsRepository.update { it.copy(calibratedNoiseFloorDbfs = floor) }
                _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Success(floor))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Throwable) {
                _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Error)
            }
        }
    }
    fun cancelNoiseCalibration() {
        calibrationJob?.cancel()
        calibrationJob = null
        if (_state.value.noiseCalibration is NoiseCalibrationState.Calibrating) {
            _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Idle)
        }
    }
    fun onNoiseCalibrationPermissionDenied() {
        _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Error)
    }
    fun resetNoiseCalibration() {
        cancelNoiseCalibration()
        _state.value = _state.value.copy(noiseCalibration = NoiseCalibrationState.Idle)
        updateSettings { it.copy(calibratedNoiseFloorDbfs = null) }
    }
    private fun enrich(state: TunerUiState, measurement: com.example.guitartunerchords.audio.AudioMeasurement): TunerUiState {
        val level = measurement.level
        val gate = measurement.gate
        return state.copy(rmsDbfs = level?.rmsDbfs ?: -240.0, noiseFloorDbfs = measurement.noiseFloorDbfs,
            snrDb = gate?.snrDb ?: 0.0, gateDbfs = gate?.gateDbfs ?: -84.0,
            confidence = measurement.pitch?.probability ?: 0.0, clippingPercent = level?.clippingPercent ?: 0.0,
            diagnostics = measurement.diagnostics)
    }
    private fun changeTargets(next: TunerUiState) {
        tuningChosen = true
        stopReference()
        resetSignalHistory()
        _state.value = next.copy(playingReference = false, playbackError = false)
    }
    fun preset(preset: TuningPreset) {
        if (preset != TuningPreset.CUSTOM) changeTargets(_state.value.withPreset(preset))
    }
    fun selectInstrument(tuning: InstrumentTuning) = changeTargets(_state.value.withInstrument(tuning))
    fun setCapo(capoFret: Int) {
        val nextStrings = stringsWithCapo(_state.value.baseStrings, capoFret)
        val manual = _state.value.manualString?.let { selected -> nextStrings.firstOrNull { it.number == selected.number } }
        changeTargets(_state.value.copy(capoFret = capoFret, targetStrings = nextStrings, manualString = manual).withoutSignal())
    }
    fun manual(string: GuitarString?) {
        changeTargets(_state.value.copy(manualString = string).withoutSignal())
    }
    fun playString(string: GuitarString) {
        val current = _state.value
        if (current.chromaticOnly || string !in current.targetStrings) return
        manual(string)
        _state.value = _state.value.copy(playingReference = true)
        val frequency = string.frequency(settings.value.a4)
        referencePlayer.play(frequency, current.instrumentTuning) { played ->
            finishReference(failed = !played)
        }
    }

    private fun stopReference() {
        referencePlayer.stop()
        if (_state.value.playingReference) finishReference(false)
    }

    private fun finishReference(failed: Boolean) {
        ignoreAudioUntil = android.os.SystemClock.elapsedRealtime() + 220L
        _state.value = _state.value.copy(playingReference = false, playbackError = failed)
    }

    fun selectAdjacentManualString(direction: Int) {
        val strings = _state.value.targetStrings
        if (strings.isEmpty()) return
        val currentIndex = _state.value.manualString?.let { selected -> strings.indexOfFirst { it.number == selected.number } } ?: -1
        val nextIndex = if (currentIndex < 0) 0 else Math.floorMod(currentIndex + direction, strings.size)
        manual(strings[nextIndex])
    }
    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepository.update(transform) }
    override fun onCleared() { stop() }
}
