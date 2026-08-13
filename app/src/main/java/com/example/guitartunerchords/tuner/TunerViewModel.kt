package com.example.guitartunerchords.tuner

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.guitartunerchords.audio.AndroidAudioRecorder
import com.example.guitartunerchords.audio.AudioCaptureConfig
import com.example.guitartunerchords.audio.AndroidNoiseFloorCalibrator
import com.example.guitartunerchords.audio.AudioRecorder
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
import com.example.guitartunerchords.data.SettingsRepository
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
)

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
    private val capture = TunerCaptureController(
        scope = viewModelScope,
        measurements = { recorderFactory(getApplication()) {
            val current = settings.value
            AudioCaptureConfig(current.sensitivity, current.calibratedNoiseFloorDbfs, current.audioProfile, current.agcEnabled)
        }.measurements() },
        onMeasurement = ::onMeasurement,
        onError = { clearMeasurement(TunerStatus.ERROR, TunerMessage.MICROPHONE_ERROR) }
    )

    fun start() {
        if (capture.isRunning || calibrationJob?.isActive == true) return
        clearMeasurement(TunerStatus.LISTENING, TunerMessage.READY)
        capture.start()
    }
    fun stop() {
        capture.stop()
        clearMeasurement(TunerStatus.IDLE, TunerMessage.STOPPED)
    }

    private fun onMeasurement(measurement: com.example.guitartunerchords.audio.AudioMeasurement) {
        signalTimeout?.cancel()
        val currentSettings = settings.value
        if (measurement.recording && !_state.value.microphoneActive) _state.value = _state.value.copy(microphoneActive = true, status = TunerStatus.LISTENING)
        if (measurement.gate?.accepted == false || (measurement.gate == null && measurement.rms < currentSettings.microphoneThreshold) || measurement.pitch == null) {
            frequencies.clear(); consecutiveMeasurements = 0
            _state.value = enrich(_state.value.copy(status = TunerStatus.QUIET, note = null, frequency = null, cents = null, target = null, level = measurement.rms, message = TunerMessage.QUIET), measurement)
            return
        }
        scheduleSignalTimeout()
        frequencies.addLast(measurement.pitch.frequency)
        if (frequencies.size > 5) frequencies.removeFirst()
        if (frequencies.size < 3) { consecutiveMeasurements++; _state.value = enrich(_state.value.copy(status = TunerStatus.LISTENING, level = measurement.rms), measurement); return }
        val frequency = frequencies.sorted()[frequencies.size / 2]
        val note = NoteCalculator.fromFrequency(frequency, currentSettings.a4, currentSettings.flats) ?: return
        val previousTarget = _state.value.target
        val nearest = _state.value.manualString ?: nearestString(frequency, _state.value.targetStrings, currentSettings.a4)
        val target = if (previousTarget != null && _state.value.manualString == null && abs(NoteCalculator.cents(frequency, previousTarget.frequency(currentSettings.a4))) < 35) previousTarget else nearest
        val cents = target?.let { NoteCalculator.cents(frequency, it.frequency(currentSettings.a4)) } ?: NoteCalculator.cents(frequency, note.frequency)
        consecutiveMeasurements++
        val inTune = consecutiveMeasurements >= 3 && target != null && abs(cents) <= currentSettings.tolerance
        _state.value = enrich(_state.value.copy(status = if (inTune) TunerStatus.IN_TUNE else TunerStatus.DETECTING, note = note, frequency = frequency, cents = cents, target = target, level = measurement.rms, message = if (inTune) TunerMessage.IN_TUNE else TunerMessage.DETECTING), measurement)
    }

    private fun scheduleSignalTimeout() {
        val version = ++signalVersion
        signalTimeout = viewModelScope.launch {
            delay(1_200)
            if (version == signalVersion && capture.isRunning) {
                frequencies.clear(); consecutiveMeasurements = 0
                _state.value = _state.value.copy(status = TunerStatus.QUIET, note = null, frequency = null, cents = null, target = null, message = TunerMessage.QUIET)
            }
        }
    }

    private fun clearMeasurement(status: TunerStatus, message: TunerMessage) {
        signalVersion++
        signalTimeout?.cancel()
        frequencies.clear(); consecutiveMeasurements = 0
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
                updateSettings { it.copy(calibratedNoiseFloorDbfs = floor) }.join()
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
    fun resetNoiseCalibration() = updateSettings { it.copy(calibratedNoiseFloorDbfs = null) }
    private fun enrich(state: TunerUiState, measurement: com.example.guitartunerchords.audio.AudioMeasurement): TunerUiState {
        val level = measurement.level
        val gate = measurement.gate
        return state.copy(rmsDbfs = level?.rmsDbfs ?: -240.0, noiseFloorDbfs = measurement.noiseFloorDbfs,
            snrDb = gate?.snrDb ?: 0.0, gateDbfs = gate?.gateDbfs ?: -84.0,
            confidence = measurement.pitch?.probability ?: 0.0, clippingPercent = level?.clippingPercent ?: 0.0,
            diagnostics = measurement.diagnostics)
    }
    fun preset(preset: TuningPreset) {
        val base = preset.strings
        _state.value = _state.value.copy(
            preset = preset,
            baseStrings = base,
            targetStrings = stringsWithCapo(base, _state.value.capoFret),
            manualString = null,
            target = null,
            chromaticOnly = preset == TuningPreset.CHROMATIC
        )
    }
    fun selectInstrument(tuning: InstrumentTuning) {
        val base = tuning.toGuitarStrings()
        _state.value = _state.value.copy(
            instrumentTuning = tuning,
            preset = TuningPreset.CHROMATIC,
            baseStrings = base,
            targetStrings = stringsWithCapo(base, _state.value.capoFret),
            manualString = null,
            target = null,
            chromaticOnly = tuning.isChromatic
        )
    }
    fun setCapo(capoFret: Int) {
        val nextStrings = stringsWithCapo(_state.value.baseStrings, capoFret)
        val manual = _state.value.manualString?.let { selected -> nextStrings.firstOrNull { it.number == selected.number } }
        _state.value = _state.value.copy(capoFret = capoFret, targetStrings = nextStrings, manualString = manual, target = manual)
    }
    fun manual(string: GuitarString?) { _state.value = _state.value.copy(manualString = string, target = string) }
    fun selectAdjacentManualString(direction: Int) {
        val strings = _state.value.targetStrings
        if (strings.isEmpty()) return
        val currentIndex = _state.value.manualString?.let { selected -> strings.indexOfFirst { it.number == selected.number } } ?: -1
        val nextIndex = if (currentIndex < 0) 0 else Math.floorMod(currentIndex + direction, strings.size)
        manual(strings[nextIndex])
    }
    fun updateSettings(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepository.update(transform) }
    override fun onCleared() { cancelNoiseCalibration(); stop() }
}
