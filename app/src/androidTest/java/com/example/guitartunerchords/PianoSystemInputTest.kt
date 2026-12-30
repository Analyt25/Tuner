package com.example.guitartunerchords

import android.Manifest
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Inject through Android's input dispatcher so system gestures and window routing participate. */
@RunWith(AndroidJUnit4::class)
class PianoSystemInputTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private data class Finger(val id: Int, val note: String, val point: Offset)

    private fun key(note: String) = compose.onNodeWithContentDescription("$note,", substring = true)

    private fun targets(): List<Finger> {
        // Semantics gives window coordinates. UiAutomation needs absolute display coordinates.
        val origin = compose.runOnIdle {
            val decor = compose.activity.window.decorView
            val screen = IntArray(2)
            val window = IntArray(2)
            decor.getLocationOnScreen(screen)
            decor.getLocationInWindow(window)
            Offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
        }
        // D minor first, then two more interior white keys. Stay below the black keys and
        // well above the navigation area regardless of density, language or system insets.
        return listOf("D4", "F4", "A4", "E4", "G4").mapIndexed { id, note ->
            val rect = key(note).assertIsDisplayed().fetchSemanticsNode().boundsInWindow
            Finger(id, note, origin + Offset(rect.center.x, rect.top + .76f * rect.height))
        }
    }

    private fun inject(downTime: Long, action: Int, fingers: List<Finger>, index: Int = 0) {
        val properties = Array(fingers.size) { i ->
            MotionEvent.PointerProperties().apply {
                id = fingers[i].id
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(fingers.size) { i ->
            MotionEvent.PointerCoords().apply {
                x = fingers[i].point.x
                y = fingers[i].point.y
                pressure = 1f
                size = .1f
            }
        }
        val event = MotionEvent.obtain(
            downTime, SystemClock.uptimeMillis(), action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),
            fingers.size, properties, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            // Synchronous injection must run on the instrumentation thread, outside runOnIdle.
            val accepted = InstrumentationRegistry.getInstrumentation().uiAutomation.injectInputEvent(event, true)
            assertTrue("Android rejected ${MotionEvent.actionToString(event.action)} for ${fingers.map { it.note }}", accepted)
        } finally {
            event.recycle()
        }
    }

    private fun assertHighlights(all: List<Finger>, held: List<Finger>) {
        for (finger in all) {
            if (finger in held) key(finger.note).assertIsSelected()
            else key(finger.note).assertIsNotSelected()
        }
        compose.onAllNodes(isSelected() and hasAnyAncestor(hasTestTag("piano_keys")))
            .assertCountEquals(held.size)
    }

    @Test fun threeFourAndFiveFingerChordsReleaseOneKeyAtATime() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.piano)).performClick()
        compose.onNodeWithTag("piano_keys").assertIsDisplayed()
        compose.onNodeWithTag("piano_mode").performClick()
        compose.onNodeWithTag("open_touch_check").performClick()
        val all = targets()
        val held = mutableListOf<Finger>()
        assertHighlights(all, held)
        for (count in 3..5) {
            val downTime = SystemClock.uptimeMillis()
            try {
                for (finger in all.take(count)) {
                    held += finger
                    val action = if (held.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN
                    inject(downTime, action, held, held.lastIndex)
                }
                assertHighlights(all, held)
                compose.onNodeWithText(compose.activity.getString(R.string.piano_touch_count, count, count))
                    .assertIsDisplayed()
                if (count == 5 && InstrumentationRegistry.getArguments().getString("capturePiano") == "true") {
                    val screenshot = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
                    requireNotNull(screenshot)
                    val output = java.io.File(compose.activity.getExternalFilesDir(null), "piano-five.png")
                    output.outputStream().use { screenshot.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    screenshot.recycle()
                }
                while (held.isNotEmpty()) {
                    // Lift from the middle first. The survivors keep their IDs as indices change.
                    val index = if (held.size > 2) held.size / 2 else 0
                    val action = if (held.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP
                    inject(downTime, action, held, index)
                    held.removeAt(index)
                    assertHighlights(all, held)
                }
            } finally {
                if (held.isNotEmpty()) runCatching { inject(downTime, MotionEvent.ACTION_CANCEL, held) }
            }
        }
    }

    @Test fun cancellingFiveSystemTouchesClearsAllHighlightsInFullscreen() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.piano)).performClick()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.piano_exit_fullscreen)).assertIsDisplayed()
        compose.onNodeWithTag("piano_keys").assertIsDisplayed()
        val all = targets()
        val held = mutableListOf<Finger>()
        val downTime = SystemClock.uptimeMillis()
        try {
            for (finger in all) {
                held += finger
                val action = if (held.size == 1) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN
                inject(downTime, action, held, held.lastIndex)
            }
            assertHighlights(all, held)
        } finally {
            inject(downTime, MotionEvent.ACTION_CANCEL, held)
        }
        assertHighlights(all, emptyList())
    }
}
