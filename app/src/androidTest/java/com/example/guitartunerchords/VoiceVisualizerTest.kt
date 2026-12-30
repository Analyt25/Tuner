package com.example.guitartunerchords

import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.guitartunerchords.ui.GuitarLightColors
import com.example.guitartunerchords.ui.VoiceVisualizer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceVisualizerTest {
    @get:Rule val compose = createComposeRule()

    @Test fun motionOnlyWhileThereIsSound() {
        val strength = mutableFloatStateOf(0f)
        val pitch = mutableStateOf<Double?>(null)
        compose.setContent {
            MaterialTheme(colorScheme = GuitarLightColors) {
                VoiceVisualizer(strength.floatValue, pitch.value, Modifier.size(300.dp, 210.dp))
            }
        }
        compose.mainClock.autoAdvance = false
        fun frameAfter(ms: Long) = with(compose) {
            mainClock.advanceTimeBy(ms)
            onNodeWithTag("voice_visualizer").captureToImage().asAndroidBitmap()
        }
        val silent = frameAfter(100)
        assertTrue(silent.sameAs(frameAfter(300)))
        compose.runOnUiThread {
            strength.floatValue = .24f
            pitch.value = 220.0
        }
        val soft = frameAfter(800)
        assertFalse(silent.sameAs(soft))
        compose.runOnUiThread { strength.floatValue = .9f }
        val loud = frameAfter(1440)
        assertFalse(soft.sameAs(loud))
        assertFalse(loud.sameAs(frameAfter(200)))
        compose.runOnUiThread {
            strength.floatValue = 0f
            pitch.value = null
        }
        assertTrue(silent.sameAs(frameAfter(1500)))
    }
}
