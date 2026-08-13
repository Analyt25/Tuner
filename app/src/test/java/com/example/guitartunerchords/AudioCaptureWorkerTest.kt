package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioCaptureConfig
import com.example.guitartunerchords.audio.AudioCaptureWorker
import com.example.guitartunerchords.audio.AudioDiagnostics
import com.example.guitartunerchords.audio.AudioDspWindow
import com.example.guitartunerchords.audio.AudioRecordSession
import com.example.guitartunerchords.audio.AudioSignalAnalyzer
import com.example.guitartunerchords.audio.PcmEncoding
import com.example.guitartunerchords.audio.PitchDetector
import com.example.guitartunerchords.audio.PitchResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class AudioCaptureWorkerTest {
    @Test fun rawLevelsAreNotReducedByTheHannWindowAndRawBufferIsPreserved() {
        val raw = FloatArray(256) { index -> (0.8 * sin(2.0 * PI * index / 32.0)).toFloat() }
        val original = raw.copyOf()
        val dsp = FloatArray(raw.size)

        AudioDspWindow.copyRemoveDcAndApplyHann(raw, dsp)

        val rawLevel = AudioSignalAnalyzer.measure(raw)
        val dspLevel = AudioSignalAnalyzer.measure(dsp)
        assertTrue(raw.contentEquals(original))
        assertEquals(0.8, rawLevel.peak, 0.0001)
        assertTrue("Hann must not be used for diagnostics", rawLevel.rms > dspLevel.rms)
    }

    @Test fun peakAndClippingComeFromRawPcmBeforeDspProcessing() {
        val raw = floatArrayOf(1.0f, -1.0f, 0.25f, -0.25f)
        val dsp = FloatArray(raw.size)

        AudioDspWindow.copyRemoveDcAndApplyHann(raw, dsp)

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
        private val failReadImmediately: Boolean = false
    ) : AudioRecordSession {
        override val sampleRate: Int = 48_000
        override val encoding: PcmEncoding = PcmEncoding.FLOAT
        override val diagnostics: AudioDiagnostics = AudioDiagnostics(sampleRate = sampleRate, encoding = encoding)
        val measurementSent = CountDownLatch(1)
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
            unblockRead.await(2, TimeUnit.SECONDS)
            return -3
        }

        override fun stopRecording() {
            stopCalls.incrementAndGet()
            recording = false
            unblockRead.countDown()
        }

        override fun release() {
            releaseCalls.incrementAndGet()
        }
    }
}
