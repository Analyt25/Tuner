package com.example.guitartunerchords.piano

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.IntBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/** Fixed-format stereo WAVs produced by tools/prepare_piano.py. Each frame packs two PCM16 samples. */
internal class PianoSamples(open: (String) -> ByteBuffer) {
    private val recordings = Array(30) { index ->
        val midi = FIRST + 3 * index
        val wav = open("piano/$midi.wav").order(ByteOrder.LITTLE_ENDIAN)
        require(wav.getInt(0) == 0x46464952 && wav.getInt(8) == 0x45564157 &&
            wav.getInt(16) == 16 && wav.getShort(20).toInt() == 1 && wav.getShort(22).toInt() == 2 &&
            wav.getInt(24) == RATE && wav.getShort(34).toInt() == 16 &&
            wav.getInt(36) == 0x61746164 && wav.getInt(40) == wav.limit() - 44) {
            "Unexpected piano recording format for $midi"
        }
        wav.position(44)
        wav.asIntBuffer()
    }

    // One recording every minor third. No key is more than one semitone from a recording.
    fun root(midi: Int) = FIRST + (midi - FIRST + 1) / 3 * 3
    fun frames(root: Int) = recordings[(root - FIRST) / 3]

    companion object {
        const val FIRST = 21
        const val RATE = 32_000
    }
}

/** Only the playback worker mutates the held keys, dampers and sample cursors. */
internal class PianoSynth(private val samples: PianoSamples, private val sampleRate: Int = SAMPLE_RATE) {
    private val voices = ArrayList<Voice>(MAX_VOICES)
    private val held = BooleanArray(109)
    private var pedal = false
    private var mixed = FloatArray(0)
    val isPlaying: Boolean get() = voices.isNotEmpty()

    fun setKeys(keys: Set<Int>, a4: Double) {
        for (midi in 21..108) if (held[midi] && midi !in keys) noteOff(midi)
        for (midi in keys) if (midi in 21..108 && !held[midi]) noteOn(midi, a4)
    }

    fun noteOn(midi: Int, a4: Double) {
        if (midi !in 21..108 || !a4.isFinite() || a4 <= 0.0) return
        held[midi] = true
        // A second strike starts from the hammer attack, leaving a short tail from the first.
        for (voice in voices) if (voice.midi == midi) voice.restrike()
        if (voices.size == MAX_VOICES) {
            val fading = voices.indexOfFirst { it.damped }
            val victim = if (fading >= 0) fading else voices.indexOfFirst { !held[it.midi] }
            voices.removeAt(victim.coerceAtLeast(0))
        }
        val root = samples.root(midi)
        val speed = PianoSamples.RATE.toDouble() / sampleRate * (a4 / 440.0) * 2.0.pow((midi - root) / 12.0)
        voices.add(Voice(midi, samples.frames(root), speed, PianoSustain.forRoot(root), sampleRate))
    }

    fun noteOff(midi: Int) {
        if (midi !in 21..108) return
        held[midi] = false
        if (!pedal) for (voice in voices) if (voice.midi == midi) voice.damped = true
    }

    fun sustain(enabled: Boolean) {
        pedal = enabled
        if (!enabled) for (voice in voices) if (!held[voice.midi]) voice.damped = true
    }

    fun stopAll() {
        voices.clear()
        held.fill(false)
        pedal = false
    }

    /** Interleaved left/right. Mix every active voice before limiting the combined signal. */
    fun render(output: ShortArray) {
        require(output.size % 2 == 0)
        if (mixed.size < output.size) mixed = FloatArray(output.size)
        else mixed.fill(0f, 0, output.size)
        for (i in voices.lastIndex downTo 0) {
            val voice = voices[i]
            if (!voice.mix(mixed, output.size, pedal)) voices.removeAt(i)
        }
        for (i in output.indices) {
            val sample = mixed[i]
            val excess = abs(sample) - 24_000f
            val limited = if (excess <= 0f) sample else {
                val level = 24_000f + 8_766f * (excess / (8_766f + excess))
                if (sample < 0f) -level else level
            }
            output[i] = limited.toInt().toShort()
        }
    }

    private class Voice(
        val midi: Int,
        val frames: IntBuffer,
        val speed: Double,
        loop: PianoSustain,
        private val rate: Int
    ) {
        private var position = 0.0
        private var attackFrames = rate * 14 / 100
        private var gain = .66f
        var damped = false
        private var decay = exp(-1.0 / (rate * if (midi < 48) .070 else .048)).toFloat()
        private var fadeStart = loop.end - PianoSustain.FADE
        private val loopLength = fadeStart - loop.start
        private var blending = false

        fun restrike() {
            // A fast repeat must not stack several full attacks of the same key.
            damped = true
            attackFrames = 0
            decay = exp(-1.0 / (rate * .006)).toFloat()
        }

        fun mix(out: FloatArray, size: Int, pedal: Boolean): Boolean {
            val sustain = pedal && !damped
            // A late pedal press must not rewind to a louder section or enter a
            // crossfade halfway through. Keep the loop period at the current level.
            if (sustain && !blending && position - speed >= fadeStart) {
                fadeStart = position.toInt() + loopLength
            }
            val canLoop = sustain && fadeStart + PianoSustain.FADE < frames.limit() - 1
            var i = 0
            while (i < size) {
                val index = position.toInt()
                if (index >= frames.limit() - 1 || gain < .0001f) return false
                val fraction = (position - index).toFloat()
                val a = frames[index]
                val b = frames[index + 1]
                var left = a.toShort() + (b.toShort() - a.toShort()) * fraction
                var right = (a shr 16) + ((b shr 16) - (a shr 16)) * fraction
                // Finish a pending crossfade on pedal-up, then play the natural tail.
                if ((canLoop || blending) && index >= fadeStart) {
                    blending = true
                    val c = frames[index - loopLength]
                    val d = frames[index - loopLength + 1]
                    val t = (index - fadeStart + fraction) / PianoSustain.FADE
                    val mix = t * t * (3f - 2f * t)
                    left += (c.toShort() + (d.toShort() - c.toShort()) * fraction - left) * mix
                    right += ((c shr 16) + ((d shr 16) - (c shr 16)) * fraction - right) * mix
                }
                out[i++] += left * gain
                out[i++] += right * gain
                if (attackFrames > 0) attackFrames-- else if (damped) gain *= decay
                position += speed
                if (blending && position >= fadeStart + PianoSustain.FADE) {
                    position -= loopLength
                    blending = false
                }
            }
            return true
        }
    }

    companion object {
        const val SAMPLE_RATE = 48_000
        const val MAX_VOICES = 32
    }
}
