package com.example.guitartunerchords.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.guitartunerchords.core.music.InstrumentTuning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** A screen owns one player. Its scope and the playback controls run on the main thread. */
internal class StringTonePlayer(private val scope: CoroutineScope) {
    private val output = Mutex()
    private var playback: Job? = null

    fun play(frequency: Double, instrument: InstrumentTuning, onFinished: (Boolean) -> Unit = {}) {
        stop()
        playback = scope.launch {
            // Even rapid A → B → C taps must wait for A's release envelope to finish.
            val played = output.withLock { playTone(frequency, instrument) }
            onFinished(played)
        }
    }

    fun stop() {
        playback?.cancel()
        playback = null
    }

    private suspend fun playTone(frequency: Double, instrument: InstrumentTuning): Boolean = withContext(Dispatchers.IO) {
        if (instrument.strings.isEmpty() || !frequency.isFinite() || frequency <= 0.0) return@withContext false
        try {
            val tone = StringTone(frequency, instrument)
            val track = createTrack() ?: return@withContext false
            try {
                if (track.state != AudioTrack.STATE_INITIALIZED) return@withContext false
                currentCoroutineContext().ensureActive()
                track.play()
                stream(track, tone)
            } finally {
                track.release()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Output can disappear during a route change. A later call opens a fresh device.
            false
        }
    }

    private suspend fun stream(track: AudioTrack, tone: StringTone): Boolean {
        var sent = 0
        suspend fun writeUntil(end: Int): Boolean {
            while (sent < end) {
                currentCoroutineContext().ensureActive()
                val next = minOf(sent + BLOCK, end)
                tone.renderUntil(next)
                val count = track.write(tone.samples, sent, next - sent, AudioTrack.WRITE_NON_BLOCKING)
                if (count < 0) return false
                sent += count
                if (sent < next) delay(2)
            }
            // A successful write means queued, so wait for the quiet tail before releasing the track.
            while (track.playbackHeadPosition < sent) delay(3)
            return true
        }

        return try {
            withTimeoutOrNull(2_500L) { writeUntil(tone.samples.size) } ?: false
        } catch (cancelled: CancellationException) {
            if (sent > 0) withContext(NonCancellable) {
                // Drain a short release without waiting indefinitely on a stalled route.
                withTimeoutOrNull(80L) { writeUntil(tone.fadeFrom(sent)) }
            }
            throw cancelled
        }
    }

    private fun createTrack(): AudioTrack? {
        val channel = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val bytes = AudioTrack.getMinBufferSize(StringTone.SAMPLE_RATE, channel, encoding)
        if (bytes <= 0) return null
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(StringTone.SAMPLE_RATE)
                    .setChannelMask(channel).setEncoding(encoding).build()
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(bytes)
            .build()
    }

    private companion object {
        const val BLOCK = StringTone.SAMPLE_RATE / 200 // 5 ms
    }
}
