package com.example.guitartunerchords.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioRecord
import android.media.audiofx.AutomaticGainControl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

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

/**
 * Captures mono PCM. Raw windows feed diagnostics and the adaptive gate; an independent,
 * preallocated DSP window receives DC removal, Hann and detector-only normalisation.
 */
class AndroidAudioRecorder(
    private val context: Context,
    private val detector: PitchDetector = YinPitchDetector(),
    private val config: () -> AudioCaptureConfig = { AudioCaptureConfig() }
) : AudioRecorder {
    override fun measurements(): Flow<AudioMeasurement> = callbackFlow {
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            close(SecurityException("RECORD_AUDIO permission is not granted"))
            return@callbackFlow
        }
        val input = AudioInputFactory(context).create(config().profile)
            ?: run { close(IllegalStateException("Microphone is unavailable or busy")); return@callbackFlow }
        val recorder = input.record
        var agc: AutomaticGainControl? = null
        var diagnostics = input.diagnostics
        if (diagnostics.profile == AudioInputProfile.SENSITIVE && config().enableAgc != false && AutomaticGainControl.isAvailable()) {
            // AGC is optional device capability; inability to create it must not disable capture.
            agc = try {
                AutomaticGainControl.create(recorder.audioSessionId)?.also { it.enabled = true }
            } catch (_: IllegalStateException) {
                null
            }
            diagnostics = diagnostics.copy(agcAvailable = true, agcEnabled = agc?.enabled == true)
        }

        lateinit var worker: AudioCaptureWorker
        worker = AudioCaptureWorker(
            session = AndroidAudioRecordSession(recorder, diagnostics),
            detector = detector,
            config = config,
            onMeasurement = { measurement ->
                if (worker.isStopping || trySend(measurement).isFailure) worker.requestStop()
            },
            onError = { error -> close(error) },
            onRelease = { agc?.release() }
        )
        worker.start()

        awaitClose {
            worker.requestStop()
            // flowOn(Dispatchers.IO) keeps this bounded wait off the UI thread. AudioRecord.stop()
            // normally unblocks READ_BLOCKING; if a vendor implementation does not, the worker
            // remains the sole owner and releases only after its loop has actually ended.
            if (!worker.awaitTermination(SHUTDOWN_TIMEOUT_MS)) {
                Thread({ worker.awaitTermination() }, "Guitar audio shutdown observer").apply {
                    isDaemon = true
                    start()
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    private class AndroidAudioRecordSession(
        private val recorder: AudioRecord,
        override val diagnostics: AudioDiagnostics
    ) : AudioRecordSession {
        override val sampleRate: Int get() = diagnostics.sampleRate
        override val encoding: PcmEncoding get() = diagnostics.encoding

        override fun startRecording() = recorder.startRecording()
        override fun isRecording(): Boolean = recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING
        override fun read(floatBuffer: FloatArray, shortBuffer: ShortArray): Int = if (encoding == PcmEncoding.FLOAT) {
            recorder.read(floatBuffer, 0, floatBuffer.size, AudioRecord.READ_BLOCKING)
        } else {
            recorder.read(shortBuffer, 0, shortBuffer.size, AudioRecord.READ_BLOCKING)
        }
        override fun stopRecording() {
            if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
        }
        override fun release() = recorder.release()
    }

    private companion object {
        const val SHUTDOWN_TIMEOUT_MS = 1_500L
    }
}
