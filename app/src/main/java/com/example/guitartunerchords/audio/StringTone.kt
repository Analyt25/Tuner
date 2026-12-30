package com.example.guitartunerchords.audio

import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.InstrumentTunings
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** One plucked string. The caller renders only as far as the output device can accept. */
internal class StringTone(frequency: Double, instrument: InstrumentTuning) {
    private enum class Timbre(
        val durationMs: Int,
        val attackMs: Int,
        val pickPosition: Double,
        val decay: Double,
        val stiffness: Double
    ) {
        GUITAR(1_650, 6, 0.17, 1.45, 0.000035),
        BASS(1_800, 8, 0.22, 1.15, 0.000075),
        UKULELE(1_450, 4, 0.13, 2.10, 0.000015)
    }

    private val timbre = when (instrument.id) {
        InstrumentTunings.standardBass.id, InstrumentTunings.standardFiveStringBass.id -> Timbre.BASS
        InstrumentTunings.standardUkulele.id -> Timbre.UKULELE
        else -> Timbre.GUITAR
    }
    val samples = ShortArray(SAMPLE_RATE * timbre.durationMs / 1_000)
    private val attack = SAMPLE_RATE * timbre.attackMs / 1_000
    private val partials: Array<Partial>
    private val gain: Double
    private var rendered = 0

    init {
        require(frequency > 0.0 && frequency < SAMPLE_RATE * 0.46)
        val pick = PI * timbre.pickPosition
        var peakBound = 0.0
        val modes = ArrayList<Partial>()
        for (n in 1..16) {
            // Keep the calibrated fundamental exact and stretch only the higher harmonics.
            val hz = frequency * n * sqrt(1.0 + timbre.stiffness * (n * n - 1))
            if (hz >= SAMPLE_RATE * 0.46) break
            val amplitude = sin(n * pick) / (sin(pick) * n.toDouble().pow(1.75))
            peakBound += abs(amplitude)
            modes += Partial(hz, amplitude, timbre.decay + 0.16 * (n * n - 1))
        }
        partials = modes.toTypedArray()
        gain = Short.MAX_VALUE * 0.82 / peakBound
    }

    /** Fill up to [end] exclusively. A short AudioTrack write may leave rendered samples pending. */
    fun renderUntil(end: Int) {
        while (rendered < end) {
            val index = rendered++
            var sample = 0.0
            for (partial in partials) sample += partial.next()
            val envelope = when {
                index < attack -> smooth(index, attack)
                index > samples.lastIndex - TAIL -> smooth(samples.lastIndex - index, TAIL)
                else -> 1.0
            }
            samples[index] = (sample * gain * envelope).toInt().toShort()
        }
    }

    /** Continue at the first unsent frame, preserving phase even after a partial device write. */
    fun fadeFrom(firstUnsent: Int): Int {
        val end = minOf(firstUnsent + RELEASE, samples.size)
        renderUntil(end)
        for (i in firstUnsent until end) {
            samples[i] = (samples[i] * smooth(end - 1 - i, RELEASE - 1)).toInt().toShort()
        }
        return end
    }

    private fun smooth(frame: Int, duration: Int): Double {
        val t = frame.toDouble() / duration
        return t * t * (3.0 - 2.0 * t)
    }

    /** Cosine recurrence for a string released from its initial displacement. */
    private class Partial(hz: Double, amplitude: Double, decay: Double) {
        private val radius = exp(-decay / SAMPLE_RATE)
        private val step = radius * cos(2.0 * PI * hz / SAMPLE_RATE)
        private val radiusSquared = radius * radius
        private var value = amplitude
        private var following = step * amplitude

        fun next(): Double {
            val current = value
            value = following
            following = 2.0 * step * value - radiusSquared * current
            return current
        }
    }

    companion object {
        const val SAMPLE_RATE = 48_000
        private const val TAIL = SAMPLE_RATE * 140 / 1_000
        private const val RELEASE = SAMPLE_RATE * 12 / 1_000
    }
}
