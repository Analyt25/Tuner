package com.example.guitartunerchords.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioRecord
import android.media.audiofx.AutomaticGainControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withTimeoutOrNull

data class AudioCaptureConfig(
    val sensitivity: Int = 50,
    val calibratedNoiseFloorDbfs: Double? = null,
    val profile: AudioInputProfile = AudioInputProfile.AUTO,
    /** null is Auto; AGC is never created for RAW. */
    val enableAgc: Boolean? = null
)

data class AudioMeasurement(
    val rms: Double,
    val peak: Double,
    val pitch: PitchResult?,
    val recording: Boolean = true,
    val level: AudioLevel? = null,
    val noiseFloorDbfs: Double = -70.0,
    val gate: GateDecision? = null,
    val diagnostics: AudioDiagnostics? = null
)

interface AudioRecorder { fun measurements(): Flow<AudioMeasurement> }

/** All app microphone users share this lock until the worker has released its AudioRecord. */
internal class MicrophoneCapture {
    private val microphone = Mutex()

    fun measurements(
        detector: PitchDetector?,
        config: () -> AudioCaptureConfig,
        open: () -> AudioRecordSession
    ): Flow<AudioMeasurement> = callbackFlow<AudioMeasurement> {
        val owner = Any()
        val session = try {
            // A vendor read can outlive stop(). Fail a new request rather than opening two inputs.
            val acquired = withTimeoutOrNull(1_500L) {
                microphone.lock(owner)
                true
            }
            check(acquired == true) { "Previous microphone session has not stopped" }
            open()
        } catch (error: Throwable) {
            if (microphone.holdsLock(owner)) microphone.unlock(owner)
            throw error
        }
        val worker = AudioCaptureWorker(
            session = session,
            detector = detector,
            config = config,
            onMeasurement = { trySend(it) },
            onError = { close(it) },
            onRelease = { microphone.unlock(owner) }
        )
        worker.start()
        awaitClose { worker.requestStop() }
    }.buffer(Channel.CONFLATED).flowOn(Dispatchers.IO)
}

/**
 * Captures mono PCM. Raw windows feed diagnostics and the adaptive gate.
 * DC removal and normalisation operate on separate detector buffers.
 */
class AndroidAudioRecorder(
    private val context: Context,
    private val detector: PitchDetector? = YinPitchDetector(),
    private val config: () -> AudioCaptureConfig = { AudioCaptureConfig() }
) : AudioRecorder {
    override fun measurements(): Flow<AudioMeasurement> = capture.measurements(detector, config) {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            throw SecurityException("RECORD_AUDIO permission is not granted")
        }
        val settings = config()
        val input = AudioInputFactory(context).create(settings.profile)
            ?: error("Microphone is unavailable or busy")
        AndroidAudioRecordSession(input.record, input.diagnostics, settings.enableAgc != false)
    }

    private class AndroidAudioRecordSession(
        private val recorder: AudioRecord,
        initialDiagnostics: AudioDiagnostics,
        private val enableAgc: Boolean
    ) : AudioRecordSession {
        private var agc: AutomaticGainControl? = null
        override var diagnostics = initialDiagnostics
            private set
        override val sampleRate: Int get() = diagnostics.sampleRate
        override val encoding: PcmEncoding get() = diagnostics.encoding

        override fun startRecording() {
            if (diagnostics.profile == AudioInputProfile.SENSITIVE && enableAgc && AutomaticGainControl.isAvailable()) {
                try {
                    agc = AutomaticGainControl.create(recorder.audioSessionId)
                    agc?.enabled = true
                    diagnostics = diagnostics.copy(agcAvailable = true, agcEnabled = agc?.enabled == true)
                } catch (_: RuntimeException) {
                    // Hardware gain control is optional.
                }
            }
            recorder.startRecording()
        }
        override fun isRecording(): Boolean = recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING
        override fun read(floatBuffer: FloatArray, shortBuffer: ShortArray): Int = if (encoding == PcmEncoding.FLOAT) {
            recorder.read(floatBuffer, 0, floatBuffer.size, AudioRecord.READ_BLOCKING)
        } else {
            recorder.read(shortBuffer, 0, shortBuffer.size, AudioRecord.READ_BLOCKING)
        }
        override fun stopRecording() {
            if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
        }
        override fun release() {
            try {
                agc?.release()
            } finally {
                recorder.release()
            }
        }
    }

    private companion object {
        val capture = MicrophoneCapture()
    }
}
