package com.example.guitartunerchords

import com.example.guitartunerchords.tuner.TunerUiState
import com.example.guitartunerchords.tuner.signalStrength
import com.example.guitartunerchords.tuner.voicePitch
import org.junit.Assert.*
import org.junit.Test

class SignalDisplayTest {
    private val sound = TunerUiState(microphoneActive = true, level = .01, gateDbfs = -60.0, rmsDbfs = -40.0)

    @Test fun noMotionWhenSilentOrStoppedEvenIfDiagnosticsRemain() {
        assertEquals(0f, sound.copy(microphoneActive = false).signalStrength())
        assertEquals(0f, sound.copy(rmsDbfs = -65.0).signalStrength())
        assertEquals(0f, sound.withoutSignal().signalStrength())
        assertEquals(0f, sound.copy(rmsDbfs = Double.NaN).signalStrength())
        assertEquals(0f, sound.copy(gateDbfs = Double.POSITIVE_INFINITY).signalStrength())
    }

    @Test fun louderSoundsAndHigherNotesDriveIndependentVisuals() {
        assertTrue(sound.signalStrength() in .32f.. .34f)
        assertTrue(sound.copy(rmsDbfs = -12.0).signalStrength() > sound.signalStrength())
        assertEquals(1f, sound.copy(rmsDbfs = 2.0).signalStrength())
        assertEquals(0f, voicePitch(null))
        assertEquals(0f, voicePitch(Double.NaN))
        assertEquals(.25f, voicePitch(440.0) - voicePitch(220.0), .0001f)
        assertEquals(1f, voicePitch(2000.0))
    }
}
