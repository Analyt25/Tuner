package com.example.guitartunerchords.piano

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.annotation.MainThread
import java.io.FileInputStream
import java.nio.channels.FileChannel
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** UI commands are asynchronous. A single worker owns both the mixer and the output track. */
class PianoPlayer(
    context: Context,
    private val onPcmWritten: ((ShortArray) -> Unit)? = null,
    private val onPlaybackError: () -> Unit = {}
) : AutoCloseable {
    private val assets = context.applicationContext.assets
    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
    private sealed interface Command {
        data class Prepare(val pedal: Boolean) : Command
        data class Strike(val midi: Int, val a4: Double) : Command
        data class Keys(val notes: Set<Int>, val a4: Double) : Command
        data class Pedal(val enabled: Boolean) : Command
        data object Stop : Command
    }

    private val commands = LinkedBlockingQueue<Command>()
    private var started = false
    @Volatile private var closed = false

    /** Prepare only the live instrument. Chord diagrams still allocate on demand. */
    @MainThread
    fun prepare(pedal: Boolean) = send(Command.Prepare(pedal))

    @MainThread
    fun setKeys(notes: Set<Int>, a4: Double) = send(Command.Keys(notes.toSet(), a4))

    @MainThread
    fun noteOn(midi: Int, a4: Double) = send(Command.Strike(midi, a4))

    @MainThread
    fun sustain(enabled: Boolean) = send(Command.Pedal(enabled))

    private fun send(command: Command) {
        if (closed) return
        commands.offer(command)
        if (!started) {
            started = true
            thread(name = "Piano playback", isDaemon = true) { playLoop() }
        }
    }

    @MainThread
    fun stopAll() {
        if (!started) return
        commands.clear()
        commands.offer(Command.Stop)
    }

    @MainThread
    override fun close() {
        closed = true
        stopAll() // Wake the worker if it is waiting for a key.
    }

    private fun playLoop() {
        // Map uncompressed assets once. Android can page out unused octaves, and the audio
        // loop never opens files or decodes compressed audio in response to a touch.
        val rate = outputRate(audioManager)
        val burst = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
            ?.toIntOrNull()?.takeIf { it in 48..(rate / 40) } ?: (rate / 200)
        val synth = try {
            PianoSynth(PianoSamples { path ->
                assets.openFd(path).use { asset ->
                    FileInputStream(asset.fileDescriptor).use { input ->
                        input.channel.map(FileChannel.MapMode.READ_ONLY, asset.startOffset, asset.length)
                    }
                }
            }, rate)
        } catch (_: Exception) {
            Handler(Looper.getMainLooper()).post {
                started = false
                commands.clear()
                if (!closed) onPlaybackError()
            }
            return
        }
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
        val blockFrames = rate / 400 // about 2.5 ms, independent of the device's mixing period
        val block = ShortArray(2 * blockFrames)
        val silence = ShortArray(block.size)
        var track: AudioTrack? = null
        var live = false
        var warmUntil = 0L
        var writtenFrames = 0
        var waitForTap = false
        var framesUntilCheck = rate
        var underruns = 0
        try {
            while (!closed) {
                var command = when {
                    synth.isPlaying -> commands.poll()
                    warmUntil == 0L -> commands.take()
                    waitForTap -> commands.poll(2, TimeUnit.MILLISECONDS)
                    else -> commands.poll()
                }
                while (command != null) {
                    when (command) {
                        is Command.Prepare -> {
                            live = true
                            warmUntil = SystemClock.elapsedRealtime() + WARM_MS
                            synth.sustain(command.pedal)
                        }
                        is Command.Strike -> synth.noteOn(command.midi, command.a4)
                        is Command.Keys -> synth.setKeys(command.notes, command.a4)
                        is Command.Pedal -> synth.sustain(command.enabled)
                        Command.Stop -> {
                            live = false
                            warmUntil = 0L
                            waitForTap = false
                            synth.stopAll()
                            track?.release()
                            track = null
                        }
                    }
                    command = commands.poll()
                }
                val playing = synth.isPlaying
                if ((!playing && warmUntil == 0L) || closed) continue
                try {
                    if (!playing && SystemClock.elapsedRealtime() >= warmUntil) {
                        track?.stop()
                        warmUntil = 0L
                        waitForTap = false
                        continue
                    }
                    val output = track ?: createTrack(rate, burst).also {
                        track = it
                        underruns = 0
                        framesUntilCheck = rate
                    }
                    if (output.playState != AudioTrack.PLAYSTATE_PLAYING) {
                        writtenFrames = 0
                        output.play()
                    }
                    // Don't block the first attack behind a full queue of silence. Once
                    // playback starts, reserve half a device burst during rests. A key
                    // wakes the timed poll immediately, even on a slow output route.
                    if (!playing && burst >= blockFrames * 2) {
                        val head = output.playbackHeadPosition
                        val target = maxOf(burst, output.bufferSizeInFrames - burst / 2)
                        waitForTap = head != 0 && writtenFrames - head >= target
                        if (waitForTap) continue
                    }
                    // Keep the output running across short rests, then let an idle phone sleep.
                    val pcm = if (playing) block else silence
                    if (playing) synth.render(block)
                    var offset = 0
                    while (offset < pcm.size && !closed) {
                        val count = output.write(pcm, offset, pcm.size - offset, AudioTrack.WRITE_BLOCKING)
                        check(count > 0) { "AudioTrack write returned $count" }
                        offset += count
                    }
                    writtenFrames += blockFrames
                    if (playing) onPcmWritten?.invoke(block.copyOf())
                    framesUntilCheck -= blockFrames
                    if (framesUntilCheck <= 0) {
                        val current = output.underrunCount
                        if (current > underruns) {
                            output.setBufferSizeInFrames(minOf(output.bufferCapacityInFrames, output.bufferSizeInFrames + burst))
                        }
                        underruns = current
                        framesUntilCheck = rate
                    }
                    if (playing && !synth.isPlaying) {
                        if (live) warmUntil = SystemClock.elapsedRealtime() + WARM_MS else output.stop()
                    }
                } catch (_: RuntimeException) {
                    // The output route may have changed. Recreate it on the next key press.
                    synth.stopAll()
                    warmUntil = 0L
                    waitForTap = false
                    track?.release()
                    track = null
                    Handler(Looper.getMainLooper()).post { if (!closed) onPlaybackError() }
                }
            }
        } finally {
            track?.release()
        }
    }

    private fun createTrack(rate: Int, burst: Int): AudioTrack {
        val channel = AudioFormat.CHANNEL_OUT_STEREO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val bufferBytes = AudioTrack.getMinBufferSize(rate, channel, encoding)
        check(bufferBytes > 0)
        val output = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder().setSampleRate(rate).setChannelMask(channel).setEncoding(encoding).build()
            )
            .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            .setBufferSizeInBytes(maxOf(bufferBytes, burst * 4 * BYTES_PER_FRAME))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        // Reserve headroom for slower devices, but queue only two bursts initially.
        try {
            output.setBufferSizeInFrames(minOf(burst * 2, bufferBytes / BYTES_PER_FRAME))
            if (Build.VERSION.SDK_INT >= 31) {
                output.setStartThresholdInFrames(minOf(burst, output.bufferSizeInFrames))
            }
        } catch (_: IllegalStateException) {
            // Some routes only support the default startup threshold.
            if (output.state != AudioTrack.STATE_INITIALIZED) {
                output.release()
                error("AudioTrack initialization failed")
            }
        }
        return output
    }

    internal companion object {
        private const val WARM_MS = 6_000L
        private const val BYTES_PER_FRAME = 4 // stereo PCM16

        fun outputRate(manager: AudioManager?): Int =
            manager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
                ?.takeIf { it == 44_100 || it == 48_000 } ?: PianoSynth.SAMPLE_RATE
    }
}
