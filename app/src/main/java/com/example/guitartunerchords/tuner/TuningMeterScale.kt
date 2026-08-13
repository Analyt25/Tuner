package com.example.guitartunerchords.tuner

/**
 * Maps the tuner reading to a horizontal meter fraction.
 *
 * The value kept in [TunerUiState] is deliberately not modified: only the visual
 * indicator is clamped to the range represented by the meter.
 */
fun meterPositionFraction(cents: Double?, rangeCents: Double = 50.0): Float {
    require(rangeCents > 0.0 && rangeCents.isFinite()) { "Meter range must be positive" }
    val visibleCents = (cents ?: 0.0).coerceIn(-rangeCents, rangeCents)
    return ((visibleCents + rangeCents) / (rangeCents * 2.0)).toFloat()
}
