package com.example.guitartunerchords

import com.example.guitartunerchords.tuner.meterPositionFraction
import org.junit.Assert.assertEquals
import org.junit.Test

class TuningMeterScaleTest {
    @Test fun meterMapsTheVisibleCentsRangeAcrossTheFullWidth() {
        assertEquals(0f, meterPositionFraction(-50.0), 0.0001f)
        assertEquals(.25f, meterPositionFraction(-25.0), 0.0001f)
        assertEquals(.5f, meterPositionFraction(0.0), 0.0001f)
        assertEquals(.75f, meterPositionFraction(25.0), 0.0001f)
        assertEquals(1f, meterPositionFraction(50.0), 0.0001f)
    }

    @Test fun meterClampsOnlyTheVisualPosition() {
        assertEquals(0f, meterPositionFraction(-63.0), 0.0001f)
        assertEquals(1f, meterPositionFraction(63.0), 0.0001f)
    }
}
