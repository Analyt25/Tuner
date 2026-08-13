package com.example.guitartunerchords.tuner

import com.example.guitartunerchords.audio.AudioMeasurement
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** Owns exactly one audio-flow collection and makes start/stop safe to repeat. */
class TunerCaptureController(
    private val scope: CoroutineScope,
    private val measurements: () -> Flow<AudioMeasurement>,
    private val onMeasurement: (AudioMeasurement) -> Unit,
    private val onError: () -> Unit
) {
    private var collection: Job? = null

    val isRunning: Boolean get() = collection?.isActive == true

    fun start() {
        if (isRunning) return
        collection = scope.launch {
            try {
                measurements().collect(onMeasurement)
            } catch (_: CancellationException) {
                // Cancellation is the ordinary stop path, not a microphone error.
            } catch (_: Throwable) {
                onError()
            }
        }
    }

    fun stop() {
        collection?.cancel()
        collection = null
    }
}
