package com.example.guitartunerchords

import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.guitartunerchords.piano.PianoScreen
import com.example.guitartunerchords.piano.PianoPlayer
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Capture only the app's stereo output, after the entire block has been accepted by AudioTrack. */
@RunWith(AndroidJUnit4::class)
class PianoAudioPathTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val sampleRate by lazy {
        PianoPlayer.outputRate(compose.activity.getSystemService(AudioManager::class.java))
    }

    private fun openPiano(whiteKeys: Int? = null, onBlock: (ShortArray) -> Unit = {}): LinkedBlockingQueue<ShortArray> {
        val audio = LinkedBlockingQueue<ShortArray>()
        val collect: (ShortArray) -> Unit = { onBlock(it); audio.offer(it) }
        compose.setContent {
            PianoScreen(440.0, false, startMidi = 60, onStartChange = {}, whiteKeys = whiteKeys,
                onWhiteKeysChange = {}, onPcmWritten = collect, onBack = {})
        }
        return audio
    }

    @Test fun firstStrikeAndStrikesAfterRestsReachAudioTrack() {
        // Measure the app path only. Hardware playback and Bluetooth latency are outside this test.
        val audible = LinkedBlockingQueue<Long>()
        openPiano { block ->
            if (block.any { it > 512 || it < -512 }) audible.offer(SystemClock.elapsedRealtimeNanos())
        }
        val c = compose.onNodeWithContentDescription("C4,", substring = true).fetchSemanticsNode().boundsInWindow
        val view = compose.activity
        fun dispatch(action: Int) = compose.runOnIdle {
            val now = SystemClock.uptimeMillis()
            val event = MotionEvent.obtain(now, now, action, c.center.x, c.bottom - c.height * .15f, 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            val start = SystemClock.elapsedRealtimeNanos()
            try { view.dispatchTouchEvent(event) } finally { event.recycle() }
            start
        }
        repeat(5) { strike ->
            SystemClock.sleep(900)
            audible.clear()
            val start = dispatch(MotionEvent.ACTION_DOWN)
            val first = audible.poll(3, TimeUnit.SECONDS) ?: error("No sound on strike $strike")
            dispatch(MotionEvent.ACTION_UP)
            assertTrue(first >= start)
            Log.i("PianoOnset", "C4 strike $strike, dispatch to non-silent PCM accepted: ${(first - start) / 1e6} ms")
        }
    }

    private fun positions(notes: List<String>): List<androidx.compose.ui.geometry.Offset> {
        val keys = compose.onNodeWithTag("piano_keys")
        val origin = keys.fetchSemanticsNode().boundsInRoot.topLeft
        return notes.map { name ->
            val rect = compose.onNodeWithContentDescription("$name,", substring = true)
                .fetchSemanticsNode().boundsInRoot
            rect.topCenter + androidx.compose.ui.geometry.Offset(0f, rect.height * .8f) - origin
        }
    }

    private fun press(notes: List<String>) {
        val points = positions(notes)
        compose.onNodeWithTag("piano_keys").performTouchInput { points.forEachIndexed { id, point -> down(id, point) } }
    }

    @Test fun onlyPedalKeepsTheNoteRingingAndSwitchingItOffDampsIt() {
        val audio = openPiano()
        val pedal = compose.onNodeWithTag("piano_pedal")
        val keys = compose.onNodeWithTag("piano_keys")
        pedal.assertIsOff()
        press(listOf("A4"))
        read(audio, 2_000)
        val natural = amplitude(read(audio, 200), 440.0)
        keys.performTouchInput { up(0) }

        pedal.performClick().assertIsOn()
        press(listOf("A4"))
        keys.performTouchInput { up(0) }
        audio.clear()
        read(audio, 2_000)
        val sustained = amplitude(read(audio, 200), 440.0)
        assertTrue("Natural $natural, pedal $sustained", natural > 0 && sustained > 4 * natural)

        audio.clear()
        pedal.performClick().assertIsOff()
        read(audio, 300)
        val damped = amplitude(read(audio, 100), 440.0)
        assertTrue("Still ringing after pedal up: $damped", damped < sustained / 10)
    }

    @Test fun heldLeftChordKeepsSoundingThroughRightHandMelody() {
        val audio = openPiano(whiteKeys = 22)
        val keys = compose.onNodeWithTag("piano_keys")
        val melody = listOf("D5" to 587.33, "F♯5" to 739.99, "A5" to 880.0, "D5" to 587.33)
        val right = positions(melody.map { it.first })
        press(listOf("C4", "E4", "G4"))
        read(audio, 300)
        for ((i, point) in right.withIndex()) {
            keys.performTouchInput { down(3, point) }
            audio.clear()
            val phrase = read(audio, 210)
            for (hz in listOf(261.63, 329.63, 392.0, melody[i].second)) {
                val value = amplitude(phrase, hz)
                assertTrue("Missing $hz Hz at melody note $i ($value)", value > 45)
            }
            keys.performTouchInput { up(3) }
        }
        audio.clear()
        read(audio, 500)
        val held = read(audio, 250)
        for (hz in listOf(261.63, 329.63, 392.0)) {
            assertTrue("Left hand lost $hz Hz", amplitude(held, hz) > 45)
        }
        keys.performTouchInput { up(0); up(1); up(2) }
    }

    @Test fun fiveFingerChordContainsAllFivePitchesInTheSameOutput() {
        val audio = openPiano()
        press(listOf("C4", "D♯4", "F♯4", "A4", "B4"))
        val chord = read(audio, 300)
        compose.onNodeWithTag("piano_keys").performTouchInput { for (id in 4 downTo 0) up(id) }
        for (hz in listOf(261.63, 311.13, 369.99, 440.0, 493.88)) {
            val value = amplitude(chord, hz)
            assertTrue("Missing $hz Hz from the five-finger chord ($value)", value > 400)
        }
    }

    @Test fun threeTouchesReachTheSameAudioBufferAndAReleasedKeyFadesIndependently() {
        val audio = openPiano()
        val keys = compose.onNodeWithTag("piano_keys")
        press(listOf("C4", "E4", "G4"))
        val chord = read(audio, 300)
        for (hz in listOf(261.63, 329.63, 392.0)) {
            val value = amplitude(chord, hz)
            assertTrue("Missing $hz Hz from the three-finger chord ($value)", value > 500)
        }
        keys.performTouchInput { up(1) }
        audio.clear()
        read(audio, 350)
        val pair = read(audio, 180)
        val c = amplitude(pair, 261.63)
        val e = amplitude(pair, 329.63)
        val g = amplitude(pair, 392.0)
        assertTrue("C and G should continue. Measured C=$c E=$e G=$g", c > 35 && g > 35 && e < minOf(c, g) / 4)
        keys.performTouchInput { up(0); up(2) }
    }

    private fun read(audio: LinkedBlockingQueue<ShortArray>, ms: Int): DoubleArray {
        val samples = DoubleArray(sampleRate * ms / 1_000)
        var filled = 0
        while (filled < samples.size) {
            val block = audio.poll(8, TimeUnit.SECONDS) ?: error("No audio after $filled stereo frames")
            for (i in block.indices step 2) {
                if (filled == samples.size) break
                samples[filled++] = .5 * (block[i] + block[i + 1])
            }
        }
        return samples
    }

    private fun amplitude(samples: DoubleArray, hz: Double): Double {
        var a = 0.0
        var b = 0.0
        for (i in samples.indices) {
            val angle = 2 * PI * i * hz / sampleRate
            val v = samples[i] * (1 - cos(2 * PI * i / samples.size))
            a += v * cos(angle)
            b += v * sin(angle)
        }
        return 2 * hypot(a, b) / samples.size
    }
}
