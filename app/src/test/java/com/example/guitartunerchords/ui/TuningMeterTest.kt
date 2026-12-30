package com.example.guitartunerchords.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TuningMeterTest {
    @Test fun taperStartsAtThirtyAndKeepsBothEndsReadable() {
        assertEquals(1f, meterHeightFactor(30f), 0f)
        assertEquals(.909f, meterHeightFactor(40f), .001f)
        assertEquals(.553f, meterHeightFactor(50f), .001f)
        for (cents in 0..50) {
            val height = meterHeightFactor(cents.toFloat())
            assertEquals(height, meterHeightFactor(-cents.toFloat()), 0f)
            if (cents <= 30) assertEquals(1f, height, 0f)
            else assertTrue(height < meterHeightFactor(cents - 1f))
        }
    }
}
