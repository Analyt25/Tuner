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

/** YIN compares successive periods. A Hann taper changes their relative amplitudes and biases bass notes sharp. */
internal object AudioDspWindow {
    fun copyRemoveDc(raw: FloatArray, output: FloatArray) {
        require(raw.size == output.size)
        var mean = 0.0
        for (sample in raw) mean += sample
        mean /= raw.size
        for (i in raw.indices) output[i] = (raw[i] - mean).toFloat()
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
    private val detector: PitchDetector?,
    private val config: () -> AudioCaptureConfig,
    private val onMeasurement: (AudioMeasurement) -> Unit,
    private val onError: (Throwable) -> Unit,
    private val onRelease: () -> Unit = {}
) {
    private val stopping = AtomicBoolean(false)
    private val startedRecording = AtomicBoolean(false)
    private var stoppedRecording = false
    private val released = AtomicBoolean(false)
    private val terminated = CountDownLatch(1)
    private val deliveryLock = Any()
    private var workerThread: Thread? = null

    fun start(name: String = "Guitar pitch analysis") {
        check(workerThread == null) { "Audio capture worker can only be started once" }
        try {
            workerThread = Thread(::runCapture, name).apply { start() }
        } catch (error: Throwable) {
            releaseOnce()
            throw error
        }
    }

    /** Stops AudioRecord first so READ_BLOCKING can return; release remains worker-owned. */
    fun requestStop() {
        synchronized(deliveryLock) { stopping.set(true) }
        if (startedRecording.get()) stopRecordingOnce()
    }

    fun awaitTermination(timeoutMillis: Long): Boolean =
        terminated.await(timeoutMillis, TimeUnit.MILLISECONDS)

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

                val cfg = config()
                val noiseFloor = cfg.calibratedNoiseFloorDbfs ?: floor.current()
                var gate = AudioSignalAnalyzer.gate(noiseFloor, cfg.sensitivity, level.rmsDbfs, gateWasOpen)
                floor.observe(level.rmsDbfs, gate.accepted)
                if (cfg.calibratedNoiseFloorDbfs == null) {
                    gate = AudioSignalAnalyzer.gate(floor.current(), cfg.sensitivity, level.rmsDbfs, gateWasOpen)
                }
                gateWasOpen = gate.accepted
                val pitch = if (detector != null && gate.accepted) {
                    AudioDspWindow.copyRemoveDc(rawWindow, dspWindow)
                    AudioDspWindow.normaliseForDetector(dspWindow, detectorWindow)
                    detector.detect(detectorWindow, session.sampleRate)
                } else null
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
            } finally {
                releaseOnce()
            }
        }
    }

    // The read can return before stopRecording() returns. Wait for stop before releasing.
    @Synchronized private fun stopRecordingOnce() {
        if (!stoppedRecording) {
            stoppedRecording = true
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
                session.release()
            } finally {
                onRelease()
                terminated.countDown()
            }
        }
    }
}
