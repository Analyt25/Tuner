package com.example.guitartunerchords

import android.Manifest
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drive the activity's actual Android touch dispatch, independently of Compose touch injection. */
@RunWith(AndroidJUnit4::class)
class PianoMotionEventTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()
    private var downTime = 0L

    private data class Finger(val id: Int, val x: Float, val y: Float)

    private fun button(label: Int) = compose.onNodeWithContentDescription(compose.activity.getString(label))
    private fun key(note: String) = compose.onNodeWithContentDescription("$note,", substring = true)
    private fun modeOption(label: Int) = compose.onNode(
        hasText(compose.activity.getString(label)) and hasAnyAncestor(hasTestTag("piano_mode_menu"))
    )

    private fun finger(id: Int, note: String): Finger {
        val bounds = key(note).fetchSemanticsNode().boundsInWindow
        return Finger(id, bounds.center.x, bounds.top + bounds.height * .8f)
    }

    private fun send(action: Int, vararg fingers: Finger) {
        compose.runOnIdle { dispatch(action, fingers) }
    }

    private fun dispatch(action: Int, fingers: Array<out Finger>) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val properties = Array(fingers.size) { i ->
            MotionEvent.PointerProperties().apply {
                id = fingers[i].id
                toolType = MotionEvent.TOOL_TYPE_FINGER
            }
        }
        val coords = Array(fingers.size) { i ->
            MotionEvent.PointerCoords().apply {
                x = fingers[i].x
                y = fingers[i].y
                pressure = 1f
                size = .1f
            }
        }
        val event = MotionEvent.obtain(
            downTime, now, action, fingers.size, properties, coords, 0, 0,
            1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0
        )
        try {
            compose.activity.dispatchTouchEvent(event)
        } finally {
            event.recycle()
        }
    }

    private fun indexed(action: Int, index: Int) = action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    @Test fun tenFingersKeepTheLeftChordThroughFastRightHandRepetitions() {
        button(R.string.piano).performClick()
        fun resetZoom() {
            button(R.string.piano_zoom_auto).performClick()
            val up = compose.activity.getString(R.string.piano_octave_up)
            compose.waitUntil(5_000) { compose.onAllNodesWithContentDescription(up).fetchSemanticsNodes().isNotEmpty() }
        }
        resetZoom()
        try {
            if (compose.onAllNodesWithContentDescription("C6,", substring = true).fetchSemanticsNodes().isEmpty()) {
                for (count in 9..15) {
                    button(R.string.piano_zoom_out).performClick()
                    val label = compose.activity.getString(R.string.piano_white_keys, count)
                    compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
                }
            }
            val left = listOf("C4", "D4", "E4", "G4", "A4")
            val right = listOf("C5", "D5", "F♯5", "A5", "C6")
            val notes = left + right
            val points = notes.mapIndexed { i, note -> note to finger(2 * i, note) }.toMap()
            val held = mutableListOf<Finger>()
            fun press(note: String) {
                held.add(points.getValue(note))
                val action = if (held.size == 1) MotionEvent.ACTION_DOWN
                    else indexed(MotionEvent.ACTION_POINTER_DOWN, held.lastIndex)
                dispatch(action, held.toTypedArray())
            }
            fun lift(note: String) {
                val index = held.indexOf(points.getValue(note))
                dispatch(indexed(MotionEvent.ACTION_POINTER_UP, index), held.toTypedArray())
                held.removeAt(index)
            }
            fun assertHeld(expected: List<String>) {
                val selected = compose.onAllNodes(isSelected() and hasAnyAncestor(hasTestTag("piano_keys")))
                    .fetchSemanticsNodes()
                    .map { it.config[SemanticsProperties.ContentDescription].single().substringBefore(',') }
                assertEquals(expected.sorted(), selected.sorted())
            }
            compose.runOnIdle { notes.forEach(::press) }
            assertHeld(notes)
            // Reuse pointer IDs and change indices before Compose has time to draw a frame.
            compose.runOnIdle {
                repeat(3) {
                    lift("F♯5")
                    lift("D5")
                    press("F♯5")
                    press("D5")
                }
                lift("A5")
                lift("F♯5")
            }
            assertHeld(left + listOf("C5", "D5", "C6"))
            compose.runOnIdle { press("F♯5"); press("A5") }
            assertHeld(notes)
            send(MotionEvent.ACTION_CANCEL, *held.toTypedArray())
            assertHeld(emptyList())
            // Cancellation can insert the touch-check bar, so read the new bounds.
            val retry = finger(0, "C5")
            send(MotionEvent.ACTION_DOWN, retry)
            assertHeld(listOf("C5"))
            send(MotionEvent.ACTION_UP, retry)
            assertHeld(emptyList())
        } finally {
            resetZoom()
        }
    }

    @Test fun threeTouchesSurviveMiddleFingerLiftAndSlideToBlackKey() {
        button(R.string.piano).performClick()
        repeat(2) { pass ->
            if (pass == 1) button(R.string.piano_exit_fullscreen).performClick()
            val c = finger(9, "C4")
            val e = finger(3, "E4")
            val g = finger(17, "G4")
            val sharp = finger(17, "F♯4")
            send(MotionEvent.ACTION_DOWN, c)
            send(indexed(MotionEvent.ACTION_POINTER_DOWN, 1), c, e)
            send(indexed(MotionEvent.ACTION_POINTER_DOWN, 2), c, e, g)
            key("C4").assertIsSelected()
            key("E4").assertIsSelected()
            key("G4").assertIsSelected()
            send(indexed(MotionEvent.ACTION_POINTER_UP, 1), c, e, g)
            key("C4").assertIsSelected()
            key("E4").assertIsNotSelected()
            key("G4").assertIsSelected()
            send(MotionEvent.ACTION_MOVE, c, sharp)
            key("C4").assertIsSelected()
            key("G4").assertIsNotSelected()
            key("F♯4").assertIsSelected()
            send(MotionEvent.ACTION_CANCEL, c, sharp)
            key("F♯4").assertIsNotSelected()
            key("C4").assertIsNotSelected()
        }
    }

    @Test fun fingersSharingAKeyCanSeparateAndReleaseIndependently() {
        button(R.string.piano).performClick()
        val c = finger(5, "C4")
        val same = c.copy(id = 12, x = c.x + 2f)
        val e = finger(5, "E4")
        send(MotionEvent.ACTION_DOWN, c)
        send(indexed(MotionEvent.ACTION_POINTER_DOWN, 1), c, same)
        send(MotionEvent.ACTION_MOVE, e, same)
        key("E4").assertIsSelected()
        key("C4").assertIsSelected()
        send(indexed(MotionEvent.ACTION_POINTER_UP, 0), e, same)
        key("E4").assertIsNotSelected()
        key("C4").assertIsSelected()
        send(MotionEvent.ACTION_UP, same)
        key("C4").assertIsNotSelected()
    }

    @Test fun interruptedPairReportsCancellationAndAllowsMoreFingersOnRetry() {
        button(R.string.piano).performClick()
        val c = finger(5, "C4")
        val e = finger(3, "E4")
        send(MotionEvent.ACTION_DOWN, c)
        send(indexed(MotionEvent.ACTION_POINTER_DOWN, 1), c, e)
        // The system can terminate a pair before it dispatches the third contact.
        send(MotionEvent.ACTION_CANCEL, c, e)
        key("C4").assertIsNotSelected()
        key("E4").assertIsNotSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.piano_touch_cancelled)).assertIsDisplayed()
        compose.onNodeWithTag("touch_help").performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.piano_phone_settings)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.close)).performClick()
        val a = finger(3, "A4")
        val d = finger(6, "D4")
        val f = finger(9, "F4")
        send(MotionEvent.ACTION_DOWN, a)
        send(indexed(MotionEvent.ACTION_POINTER_DOWN, 1), a, d)
        send(indexed(MotionEvent.ACTION_POINTER_DOWN, 2), a, d, f)
        compose.onNodeWithText(compose.activity.getString(R.string.piano_touch_count, 3, 3)).assertIsDisplayed()
        key("F4").assertIsSelected()
        send(indexed(MotionEvent.ACTION_POINTER_UP, 1), a, d, f)
        send(indexed(MotionEvent.ACTION_POINTER_UP, 1), a, f)
        send(MotionEvent.ACTION_UP, a)
        compose.onNodeWithText(compose.activity.getString(R.string.piano_touch_count, 0, 3)).assertIsDisplayed()
        compose.onNodeWithTag("close_touch_check").performClick()
        compose.onNodeWithTag("touch_check").assertDoesNotExist()
    }

    @Test fun customChordCanBeAssembledAcrossOctavesAndCleared() {
        button(R.string.piano).performClick()
        compose.onNodeWithTag("piano_mode").performClick()
        modeOption(R.string.piano_mode_custom).performClick()
        val play = compose.onNodeWithTag("chord_play")
        play.assertIsNotEnabled()
        for (note in listOf("C4", "D♯4", "G4", "B4")) {
            val point = finger(4, note)
            send(MotionEvent.ACTION_DOWN, point)
            send(MotionEvent.ACTION_UP, point)
            key(note).assertIsSelected()
        }
        button(R.string.piano_octave_up).performClick()
        val next = finger(4, "D5")
        send(MotionEvent.ACTION_DOWN, next)
        send(MotionEvent.ACTION_UP, next)
        compose.onNodeWithText(compose.activity.getString(R.string.piano_chord_count, 5, 32)).assertIsDisplayed()
        play.performClick()
        compose.onNodeWithTag("chord_clear").performClick()
        play.assertIsNotEnabled()
        key("D5").assertIsNotSelected()
        button(R.string.piano_octave_down).performClick()
        key("C4").assertIsNotSelected()
    }

    @Test fun chordModeSharesPitchesAndLeavesPedalOnAcrossOctaves() {
        button(R.string.piano).performClick()
        val pedal = compose.onNodeWithTag("piano_pedal")
        val mode = compose.onNodeWithTag("piano_mode")
        pedal.assertIsOff().performClick().assertIsOn()
        mode.performClick()
        modeOption(R.string.piano_mode_single).assertIsSelected()
        modeOption(R.string.piano_mode_major).performClick()
        val c = finger(1, "C4")
        val g = finger(8, "G4")
        send(MotionEvent.ACTION_DOWN, c)
        key("C4").assertIsSelected()
        key("E4").assertIsSelected()
        key("G4").assertIsSelected()
        send(indexed(MotionEvent.ACTION_POINTER_DOWN, 1), c, g)
        key("B4").assertIsSelected()
        send(indexed(MotionEvent.ACTION_POINTER_UP, 1), c, g)
        key("B4").assertIsNotSelected()
        key("G4").assertIsSelected()
        send(MotionEvent.ACTION_UP, c)
        key("G4").assertIsNotSelected()
        mode.performClick()
        modeOption(R.string.piano_mode_minor).performClick()
        send(MotionEvent.ACTION_DOWN, c)
        key("D♯4").assertIsSelected()
        key("E4").assertIsNotSelected()
        send(MotionEvent.ACTION_UP, c)
        button(R.string.piano_octave_up).performClick()
        pedal.assertIsOn().performClick().assertIsOff()
    }
}
