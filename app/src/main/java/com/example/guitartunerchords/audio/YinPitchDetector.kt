package com.example.guitartunerchords.audio

import kotlin.math.abs

/** YIN difference-function detector. It favours the fundamental over FFT harmonics. */
class YinPitchDetector(
    private val threshold: Double = 0.15,
    private val minFrequency: Double = 40.0,
    private val maxFrequency: Double = 1500.0
) : PitchDetector {
    private var difference = DoubleArray(0)
    private var cmnd = DoubleArray(0)
    override fun detect(samples: FloatArray, sampleRate: Int): PitchResult? {
        if (sampleRate <= 0 || samples.size < 32 || !threshold.isFinite() || minFrequency <= 0.0 || maxFrequency <= minFrequency) return null
        if (samples.any { !it.isFinite() }) return null
        val n = samples.size
        val maxTau = minOf(n / 2, (sampleRate / minFrequency).toInt())
        val minTau = maxOf(2, (sampleRate / maxFrequency).toInt())
        if (maxTau <= minTau) return null
        if (difference.size < maxTau + 1) difference = DoubleArray(maxTau + 1)
        if (cmnd.size < maxTau + 1) cmnd = DoubleArray(maxTau + 1)
        val diff = difference
        for (tau in 1..maxTau) {
            var sum = 0.0
            for (i in 0 until n - tau) { val d = samples[i] - samples[i + tau]; sum += d * d }
            diff[tau] = sum
        }
        var running = 0.0
        cmnd[0] = 1.0
        for (tau in 1..maxTau) { running += diff[tau]; cmnd[tau] = if (running == 0.0) 1.0 else diff[tau] * tau / running }
        var tau = -1
        for (i in minTau..maxTau) if (cmnd[i] < threshold) { tau = i; while (tau + 1 <= maxTau && cmnd[tau + 1] < cmnd[tau]) tau++; break }
        if (tau < 0) {
            val fallback = (minTau..maxTau).minByOrNull { cmnd[it] } ?: return null
            if (cmnd[fallback] > 0.32) return null
            tau = fallback
        }
        val refined = if (tau > 1 && tau < maxTau) {
            val a = cmnd[tau - 1]; val b = cmnd[tau]; val c = cmnd[tau + 1]
            val denominator = 2 * (a - 2 * b + c)
            if (abs(denominator) > 1e-12) tau + (a - c) / denominator else tau.toDouble()
        } else tau.toDouble()
        if (!refined.isFinite() || refined <= 0.0) return null
        val frequency = sampleRate / refined
        val probability = (1.0 - cmnd[tau]).coerceIn(0.0, 1.0)
        return PitchResult(frequency, probability).takeIf { frequency.isFinite() && frequency in minFrequency..maxFrequency && probability >= 0.55 }
    }
}
