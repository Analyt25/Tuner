package com.example.guitartunerchords

import com.example.guitartunerchords.audio.AudioMeasurement
import com.example.guitartunerchords.tuner.TunerCaptureController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class TunerCaptureControllerTest {
    @Test fun startAndStopAreIdempotentAndCancelTheAudioFlow() = runBlocking {
        val fake = FakeAudioSource()
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val received = AtomicInteger()
        val controller = TunerCaptureController(scope, fake::stream, { received.incrementAndGet() }) { error("unexpected error") }
        controller.start(); await { fake.starts.get() == 1 }
        controller.start(); delay(20)
        assertEquals(1, fake.starts.get())
        fake.frames.emit(AudioMeasurement(.1, .2, null)); await { received.get() == 1 }
        controller.stop(); await { fake.stops.get() == 1 }
        controller.stop()
        assertFalse(controller.isRunning)
        scope.cancel()
    }

    @Test fun recordingErrorIsReportedAndASecondStartRecovers() = runBlocking {
        val fake = FakeAudioSource(failFirst = true)
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val errors = AtomicInteger()
        val controller = TunerCaptureController(scope, fake::stream, { }) { errors.incrementAndGet() }
        controller.start(); await { errors.get() == 1 }
        assertFalse(controller.isRunning)
        controller.start(); await { fake.starts.get() == 2 }
        assertTrue(controller.isRunning)
        controller.stop(); scope.cancel()
    }

    private suspend fun await(predicate: () -> Boolean) {
        repeat(100) { if (predicate()) return; delay(10) }
        error("Timed out waiting for fake audio flow")
    }

    private class FakeAudioSource(private var failFirst: Boolean = false) {
        val starts = AtomicInteger()
        val stops = AtomicInteger()
        val frames = MutableSharedFlow<AudioMeasurement>(extraBufferCapacity = 1)
        fun stream(): Flow<AudioMeasurement> = if (failFirst) {
            failFirst = false
            flow { starts.incrementAndGet(); throw IOException("fake recording failure") }
        } else {
            frames.onStart { starts.incrementAndGet() }.onCompletion { stops.incrementAndGet() }
        }
    }
}
