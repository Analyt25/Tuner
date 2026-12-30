package com.example.guitartunerchords.tuner

import kotlin.math.log2

/** Map the usable range above the adaptive noise gate to a bounded visual envelope. */
internal fun TunerUiState.signalStrength(): Float {
    if (!microphoneActive || !level.isFinite() || level <= 0 || !rmsDbfs.isFinite() || !gateDbfs.isFinite()) return 0f
    val floor = gateDbfs.coerceIn(-84.0, -6.0)
    return ((rmsDbfs - floor) / (0.0 - floor)).coerceIn(0.0, 1.0).toFloat()
}

/** One octave produces the same visual change in every register. */
internal fun voicePitch(frequency: Double?): Float =
    if (frequency == null || !frequency.isFinite() || frequency <= 0.0) 0f
    else (log2(frequency / 65.4) / 4.0).toFloat().coerceIn(0f, 1f)
