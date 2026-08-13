package com.example.guitartunerchords.audio

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

/**
 * Small platform boundary used by [AudioCaptureWorker].  Keeping the blocking operations here
 * lets the capture lifecycle be tested with a fake session on the JVM.
 */
internal interface AudioRecordSession {
    val sampleRate: Int
    val encoding: PcmEncoding
    val diagnostics: AudioDiagnostics

    fun startRecording()
    fun isRecording(): Boolean
    fun read(floatBuffer: FloatArray, shortBuffer: ShortArray): Int
    fun stopRecording()
    fun release()
}

/** Copies raw PCM into a DSP-only buffer, preserving the diagnostics input exactly as read. */
internal object AudioDspWindow {
    fun copyRemoveDcAndApplyHann(raw: FloatArray, output: FloatArray) {
        require(raw.size == output.size)
        var mean = 0.0
        for (sample in raw) mean += sample
        mean /= raw.size
        val denominator = (raw.size - 1).coerceAtLeast(1)
        for (i in raw.indices) {
            val hann = 0.5 - 0.5 * kotlin.math.cos(2.0 * Math.PI * i / denominator)
            output[i] = ((raw[i] - mean) * hann).toFloat()
        }
    }

    fun normaliseForDetector(input: FloatArray, output: FloatArray) {
        require(input.size == output.size)
        var peak = 0.0
        for (sample in input) peak = maxOf(peak, abs(sample.toDouble()))
        val gain = if (peak > 1e-7) (0.75 / peak).coerceAtMost(12.0) else 1.0
        for (index in input.indices) {
            output[index] = (input[index] * gain.toFloat()).coerceIn(-0.98f, 0.98f)
        }
    }
}

/**
 * Owns one blocking AudioRecord loop.  Only this worker releases the session, and it does so
 * after its read loop has exited.  [requestStop] is safe from another thread and calls stop to
 * unblock a blocking read.
 */
internal class AudioCaptureWorker(
    private val session: AudioRecordSession,
    private val detector: PitchDetector,
    private val config: () -> AudioCaptureConfig,
    private val onMeasurement: (AudioMeasurement) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val onRelease: () -> Unit = {}
) {
    private val stopping = AtomicBoolean(false)
    private val startedRecording = AtomicBoolean(false)
    private val stoppedRecording = AtomicBoolean(false)
    private val released = AtomicBoolean(false)
    private val terminated = CountDownLatch(1)
    private val deliveryLock = Any()
    private var workerThread: Thread? = null

    val isStopping: Boolean get() = stopping.get()

    fun start(name: String = "Guitar pitch analysis") {
        check(workerThread == null) { "Audio capture worker can only be started once" }
        workerThread = Thread(::runCapture, name).apply { start() }
    }

    /** Stops AudioRecord first so READ_BLOCKING can return; release remains worker-owned. */
    fun requestStop() {
        synchronized(deliveryLock) { stopping.set(true) }
        if (startedRecording.get()) stopRecordingOnce()
    }

    fun awaitTermination(timeoutMillis: Long): Boolean =
        terminated.await(timeoutMillis, TimeUnit.MILLISECONDS)

    /** Used only by a background fallback observer; never call this from the UI thread. */
    fun awaitTermination() {
        terminated.await()
    }

    private fun runCapture() {
        val windowSize = 6_144
        val hopSize = 1_024
        val ring = FloatArray(windowSize)
        val rawWindow = FloatArray(windowSize)
        val dspWindow = FloatArray(windowSize)
        val detectorWindow = FloatArray(windowSize)
        val shortBuffer = ShortArray(hopSize)
        val floatBuffer = FloatArray(hopSize)
        val floor = NoiseFloorEstimator()
        var written = 0
        var enoughSamples = 0
        var gateWasOpen = false

        try {
            if (stopping.get()) return
            session.startRecording()
            startedRecording.set(true)
            if (!session.isRecording()) error("AudioRecord did not start")
            if (stopping.get()) return
            while (!stopping.get()) {
                val count = session.read(floatBuffer, shortBuffer)
                if (count < 0) throw IllegalStateException("AudioRecord read failed: $count")
                if (count == 0) continue
                for (i in 0 until count) {
                    ring[written] = if (session.encoding == PcmEncoding.FLOAT) {
                        floatBuffer[i].coerceIn(-1f, 1f)
                    } else {
                        shortBuffer[i] / 32768f
                    }
                    written = (written + 1) % windowSize
                }
                enoughSamples = (enoughSamples + count).coerceAtMost(windowSize)
                if (enoughSamples < windowSize || stopping.get()) continue

                for (i in rawWindow.indices) rawWindow[i] = ring[(written + i) % windowSize]
                // Diagnostics and the gate deliberately use unmodified PCM.
                val level = AudioSignalAnalyzer.measure(rawWindow)
                AudioDspWindow.copyRemoveDcAndApplyHann(rawWindow, dspWindow)
                AudioDspWindow.normaliseForDetector(dspWindow, detectorWindow)

                val cfg = config()
                val noiseFloor = cfg.calibratedNoiseFloorDbfs ?: floor.current()
                var gate = AudioSignalAnalyzer.gate(noiseFloor, cfg.sensitivity, level.rmsDbfs, gateWasOpen)
                floor.observe(level.rmsDbfs, gate.accepted)
                if (cfg.calibratedNoiseFloorDbfs == null) {
                    gate = AudioSignalAnalyzer.gate(floor.current(), cfg.sensitivity, level.rmsDbfs, gateWasOpen)
                }
                gateWasOpen = gate.accepted
                val pitch = if (gate.accepted) detector.detect(detectorWindow, session.sampleRate) else null
                synchronized(deliveryLock) {
                    if (!stopping.get()) {
                        onMeasurement(
                            AudioMeasurement(
                                rms = level.rms,
                                peak = level.peak,
                                pitch = pitch,
                                recording = true,
                                level = level,
                                noiseFloorDbfs = cfg.calibratedNoiseFloorDbfs ?: floor.current(),
                                gate = gate,
                                diagnostics = session.diagnostics.copy(dspWindowSize = windowSize)
                            )
                        )
                    }
                }
            }
        } catch (error: Throwable) {
            // A negative read is expected after requestStop() unblocks READ_BLOCKING.
            if (!stopping.get()) onError(error)
        } finally {
            try {
                if (startedRecording.get()) stopRecordingOnce()
                releaseOnce()
            } finally {
                terminated.countDown()
            }
        }
    }

    private fun stopRecordingOnce() {
        if (stoppedRecording.compareAndSet(false, true)) {
            try {
                session.stopRecording()
            } catch (_: IllegalStateException) {
                // The recorder may already be stopped after a failed start; release still follows.
            }
        }
    }

    private fun releaseOnce() {
        if (released.compareAndSet(false, true)) {
            try {
                onRelease()
            } finally {
                session.release()
            }
        }
    }
}
