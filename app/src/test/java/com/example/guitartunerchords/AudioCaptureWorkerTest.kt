package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioCaptureConfig
import com.example.guitartunerchords.audio.AudioCaptureWorker
import com.example.guitartunerchords.audio.AudioDiagnostics
import com.example.guitartunerchords.audio.AudioDspWindow
import com.example.guitartunerchords.audio.AudioRecordSession
import com.example.guitartunerchords.audio.AudioSignalAnalyzer
import com.example.guitartunerchords.audio.MicrophoneCapture
import com.example.guitartunerchords.audio.NoiseFloorCalibration
import com.example.guitartunerchords.audio.PcmEncoding
import com.example.guitartunerchords.audio.PitchDetector
import com.example.guitartunerchords.audio.PitchResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioCaptureWorkerTest {
    @Test fun removingDcPreservesRawBufferAndSignalAmplitude() {
        val raw = FloatArray(256) { index -> (0.1 + 0.8 * sin(2.0 * PI * index / 32.0)).toFloat() }
        val original = raw.copyOf()
        val dsp = FloatArray(raw.size)

        AudioDspWindow.copyRemoveDc(raw, dsp)

        val rawLevel = AudioSignalAnalyzer.measure(raw)
        val dspLevel = AudioSignalAnalyzer.measure(dsp)
        assertTrue(raw.contentEquals(original))
        assertEquals(0.9, rawLevel.peak, 0.0001)
        assertEquals(0.8, dspLevel.peak, 0.0001)
        assertEquals(0.0, dsp.average(), 0.0001)
    }

    @Test fun peakAndClippingComeFromRawPcmBeforeDspProcessing() {
        val raw = floatArrayOf(1.0f, -1.0f, 0.25f, -0.25f)
        val dsp = FloatArray(raw.size)

        AudioDspWindow.copyRemoveDc(raw, dsp)
        AudioDspWindow.normaliseForDetector(dsp, dsp)

        val rawLevel = AudioSignalAnalyzer.measure(raw)
        assertEquals(1.0, rawLevel.peak, 0.0001)
        assertEquals(50.0, rawLevel.clippingPercent, 0.0001)
        assertTrue(AudioSignalAnalyzer.measure(dsp).peak < rawLevel.peak)
    }

    @Test fun normalStopSuppressesReadErrorAndReleasesExactlyOnce() {
        val fake = FakeSession()
        val measurements = AtomicInteger()
        val errors = AtomicInteger()
        val worker = worker(fake, measurements, errors)

        worker.start()
        assertTrue(fake.measurementSent.await(2, TimeUnit.SECONDS))
        worker.requestStop()
        worker.requestStop()

        assertTrue(worker.awaitTermination(2_000))
        val deliveredAtStop = measurements.get()
        Thread.sleep(30)
        assertEquals(deliveredAtStop, measurements.get())
        assertEquals(0, errors.get())
        assertEquals(1, fake.stopCalls.get())
        assertEquals(1, fake.releaseCalls.get())
    }

    @Test fun actualReadFailureReachesErrorCallbackAndStillReleases() {
        val fake = FakeSession(failReadImmediately = true)
        val errors = AtomicInteger()
        val worker = worker(fake, AtomicInteger(), errors)

        worker.start()

        assertTrue(worker.awaitTermination(2_000))
        assertEquals(1, errors.get())
        assertEquals(1, fake.releaseCalls.get())
    }

    @Test fun aSecondStartStopCycleWorksAfterTheFirstSessionReleased() {
        val first = FakeSession()
        val firstWorker = worker(first, AtomicInteger(), AtomicInteger())
        firstWorker.start()
        assertTrue(first.measurementSent.await(2, TimeUnit.SECONDS))
        firstWorker.requestStop()
        assertTrue(firstWorker.awaitTermination(2_000))

        val second = FakeSession()
        val secondWorker = worker(second, AtomicInteger(), AtomicInteger())
        secondWorker.start()
        assertTrue(second.measurementSent.await(2, TimeUnit.SECONDS))
        secondWorker.requestStop()
        assertTrue(secondWorker.awaitTermination(2_000))

        assertEquals(1, first.releaseCalls.get())
        assertEquals(1, second.releaseCalls.get())
        assertFalse(first.recording)
        assertFalse(second.recording)
    }

    @Test fun cancellingCalibrationStopsBlockedReadAndTunerWaitsForRelease() = runBlocking {
        val capture = MicrophoneCapture()
        val allowRelease = CountDownLatch(1)
        val calibrating = FakeSession(allowRelease = allowRelease)
        val calibration = launch(Dispatchers.Default) {
            val frames = capture.measurements(null, { AudioCaptureConfig() }) { calibrating }
            NoiseFloorCalibration.measure(frames, onProgress = {})
        }
        assertTrue(calibrating.blockedRead.await(2, TimeUnit.SECONDS))
        withTimeout(1_000) { calibration.cancelAndJoin() }
        assertTrue(calibrating.releasing.await(1, TimeUnit.SECONDS))
        assertEquals(1, calibrating.stopCalls.get())

        val opened = CountDownLatch(1)
        val tuning = FakeSession()
        val tuner = async(Dispatchers.Default) {
            capture.measurements(null, { AudioCaptureConfig() }) {
                opened.countDown()
                tuning
            }.first()
        }
        try {
            assertFalse(opened.await(100, TimeUnit.MILLISECONDS))
        } finally {
            allowRelease.countDown()
        }
        val measurement = withTimeout(2_000) { tuner.await() }
        assertEquals(1, calibrating.releaseCalls.get())
        assertEquals(0.1, measurement.rms, 0.0001)
        assertTrue(tuning.releasing.await(1, TimeUnit.SECONDS))
    }

    @Test fun failedOpenDoesNotBlockTheNextCapture() = runBlocking {
        val capture = MicrophoneCapture()
        val failed = capture.measurements(null, { AudioCaptureConfig() }) { error("Unavailable") }
        assertEquals("Unavailable", runCatching { failed.first() }.exceptionOrNull()?.message)
        val frames = capture.measurements(null, { AudioCaptureConfig() }) { FakeSession() }
        assertTrue(withTimeout(2_000) { frames.first() }.recording)
    }

    private fun worker(
        session: FakeSession,
        measurements: AtomicInteger,
        errors: AtomicInteger
    ): AudioCaptureWorker = AudioCaptureWorker(
        session = session,
        detector = object : PitchDetector {
            override fun detect(samples: FloatArray, sampleRate: Int): PitchResult? = null
        },
        config = { AudioCaptureConfig(sensitivity = 100, calibratedNoiseFloorDbfs = -70.0) },
        onMeasurement = {
            measurements.incrementAndGet()
            session.measurementSent.countDown()
        },
        onError = { errors.incrementAndGet() }
    )

    private class FakeSession(
        private val failReadImmediately: Boolean = false,
        private val allowRelease: CountDownLatch = CountDownLatch(0)
    ) : AudioRecordSession {
        override val sampleRate: Int = 48_000
        override val encoding: PcmEncoding = PcmEncoding.FLOAT
        override val diagnostics: AudioDiagnostics = AudioDiagnostics(sampleRate = sampleRate, encoding = encoding)
        val measurementSent = CountDownLatch(1)
        val blockedRead = CountDownLatch(1)
        val releasing = CountDownLatch(1)
        val stopCalls = AtomicInteger()
        val releaseCalls = AtomicInteger()
        private val unblockRead = CountDownLatch(1)
        private var readCount = 0
        @Volatile var recording = false

        override fun startRecording() {
            recording = true
        }

        override fun isRecording(): Boolean = recording

        override fun read(floatBuffer: FloatArray, shortBuffer: ShortArray): Int {
            if (failReadImmediately) return -3
            if (readCount++ < 6) {
                floatBuffer.fill(0.1f)
                return floatBuffer.size
            }
            blockedRead.countDown()
            unblockRead.await(2, TimeUnit.SECONDS)
            return -3
        }

        override fun stopRecording() {
            stopCalls.incrementAndGet()
            recording = false
            unblockRead.countDown()
        }

        override fun release() {
            releasing.countDown()
            allowRelease.await(3, TimeUnit.SECONDS)
            releaseCalls.incrementAndGet()
        }
    }
}
