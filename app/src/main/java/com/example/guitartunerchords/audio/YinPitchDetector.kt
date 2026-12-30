package com.example.guitartunerchords.audio

import kotlin.math.ceil

/** YIN difference-function detector. It favours the fundamental over FFT harmonics. */
class YinPitchDetector(
    private val threshold: Double = 0.15,
    private val minFrequency: Double = 27.0,
    private val maxFrequency: Double = 1500.0
) : PitchDetector {
    private var difference = DoubleArray(0)
    private var filtered = FloatArray(0)

    override fun detect(samples: FloatArray, sampleRate: Int): PitchResult? {
        if (sampleRate <= 0 || samples.size < 32 || !threshold.isFinite()) return null
        if (!minFrequency.isFinite() || !maxFrequency.isFinite() || minFrequency <= 0.0 || maxFrequency <= minFrequency) return null
        if (samples.any { !it.isFinite() }) return null

        // Halve the cost on both axes of the lag search while retaining at least
        // 12 samples per period at the top of the tuner's range.
        val halveRate = sampleRate >= 24 * maxFrequency
        val rate = if (halveRate) sampleRate / 2.0 else sampleRate.toDouble()
        val n = if (halveRate) filterAndDecimate(samples) else samples.size
        val signal = if (halveRate) filtered else samples
        val maxTau = minOf(n / 2, ceil(rate / minFrequency).toInt())
        val minTau = maxOf(2, (rate / maxFrequency).toInt())
        if (maxTau <= minTau) return null
        if (difference.size < maxTau + 2) difference = DoubleArray(maxTau + 2)

        var running = 0.0
        var previous = 1.0
        var best = 1.0
        var tau = -1
        // Evaluate one extra lag to confirm a minimum even at the low-frequency
        // boundary. A still-falling curve is not evidence of a note at that limit.
        for (lag in 1..maxTau + 1) {
            var sum = 0.0
            for (i in 0 until n - lag) {
                val d = signal[i] - signal[i + lag]
                sum += d * d
            }
            difference[lag] = sum
            running += sum
            val cmnd = if (running == 0.0) 1.0 else sum * lag / running
            if (lag > minTau && previous <= cmnd && previous < best) {
                tau = lag - 1
                best = previous
                if (best < threshold) break
            }
            previous = cmnd
        }
        if (tau < 0 || (best >= threshold && best > 0.32)) return null

        // The raw difference is more symmetric near the minimum than the
        // cumulative mean normalised difference used to select the period.
        val left = difference[tau - 1]
        val right = difference[tau + 1]
        val curvature = left - 2 * difference[tau] + right
        val offset = if (curvature > 0.0) ((left - right) / (2 * curvature)).coerceIn(-0.5, 0.5) else 0.0
        val frequency = rate / (tau + offset)
        val probability = 1.0 - best
        return PitchResult(frequency, probability).takeIf { frequency in minFrequency..maxFrequency && probability >= 0.55 }
    }

    /** Short moving average suppresses high-frequency noise before 2:1 decimation. */
    private fun filterAndDecimate(samples: FloatArray): Int {
        val taps = 8
        val count = (samples.size - taps) / 2 + 1
        if (filtered.size < count) filtered = FloatArray(count)
        for (i in 0 until count) {
            var sum = 0f
            for (j in 0 until taps) sum += samples[2 * i + j]
            filtered[i] = sum / taps
        }
        return count
    }
}
