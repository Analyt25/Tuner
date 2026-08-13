package com.example.guitartunerchords.eartraining

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.sin

interface TonePlayer {
    fun play(frequenciesHz: List<Double>)
    fun stop()
    fun release()
}

/** Short sine tones with envelope ramps; generation and blocking AudioTrack writes never run on the main thread. */
class AndroidTonePlayer(context: Context) : TonePlayer {
    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "Ear-training tone playback").apply { isDaemon = true }
    }
    private val generation = AtomicInteger(0)
    private val activeTrack = AtomicReference<AudioTrack?>(null)
    private val hasAudioFocus = AtomicBoolean(false)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()
    private val audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(audioAttributes)
        .setOnAudioFocusChangeListener { change ->
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stop()
        }
        .build()

    override fun play(frequenciesHz: List<Double>) {
        if (frequenciesHz.isEmpty() || frequenciesHz.any { it <= 0.0 || !it.isFinite() }) return
        stop()
        if (!requestAudioFocus()) return
        val currentGeneration = generation.incrementAndGet()
        executor.execute {
            val samples = createSamples(frequenciesHz)
            if (generation.get() != currentGeneration) return@execute
            val track = createTrack() ?: run {
                abandonAudioFocus()
                return@execute
            }
            activeTrack.set(track)
            try {
                track.setVolume(1f)
                track.play()
                track.write(samples, 0, samples.size, AudioTrack.WRITE_BLOCKING)
            } catch (_: IllegalArgumentException) {
                // A device may reject a route while it is changing; release and allow a later retry.
            } catch (_: IllegalStateException) {
                // stop() can release the track while a queued playback is being cancelled.
            } finally {
                if (activeTrack.compareAndSet(track, null)) {
                    try { track.stop() } catch (_: IllegalStateException) { }
                    track.release()
                    abandonAudioFocus()
                }
            }
        }
    }

    override fun stop() {
        generation.incrementAndGet()
        activeTrack.getAndSet(null)?.let { track ->
            try { track.pause(); track.flush() } catch (_: IllegalStateException) { }
            track.release()
        }
        abandonAudioFocus()
    }

    override fun release() {
        stop()
        executor.shutdownNow()
    }

    private fun createSamples(frequenciesHz: List<Double>): ShortArray {
        val toneSamples = (SAMPLE_RATE * TONE_SECONDS).toInt()
        val pauseSamples = (SAMPLE_RATE * PAUSE_SECONDS).toInt()
        return ShortArray(frequenciesHz.size * toneSamples + (frequenciesHz.size - 1) * pauseSamples).also { output ->
            var offset = 0
            frequenciesHz.forEachIndexed { toneIndex, frequency ->
                for (index in 0 until toneSamples) {
                    val envelope = envelope(index, toneSamples)
                    output[offset + index] = (sin(2.0 * PI * frequency * index / SAMPLE_RATE) * envelope * AMPLITUDE).toInt().toShort()
                }
                offset += toneSamples
                if (toneIndex != frequenciesHz.lastIndex) offset += pauseSamples
            }
        }
    }

    private fun envelope(index: Int, size: Int): Double {
        val rampSamples = (SAMPLE_RATE * RAMP_SECONDS).toInt()
        return minOf(1.0, index.toDouble() / rampSamples, (size - 1 - index).toDouble() / rampSamples).coerceAtLeast(0.0)
    }

    private fun createTrack(): AudioTrack? {
        val minBuffer = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) return null
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(minBuffer * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }
        return track
    }

    private fun requestAudioFocus(): Boolean {
        val granted = audioManager?.requestAudioFocus(audioFocusRequest) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        hasAudioFocus.set(granted)
        return granted
    }

    private fun abandonAudioFocus() {
        if (hasAudioFocus.compareAndSet(true, false)) audioManager?.abandonAudioFocusRequest(audioFocusRequest)
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val TONE_SECONDS = 0.58
        const val PAUSE_SECONDS = 0.10
        const val RAMP_SECONDS = 0.018
        const val AMPLITUDE = 8_000.0
    }
}
