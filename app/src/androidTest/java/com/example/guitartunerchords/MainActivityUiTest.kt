package com.example.guitartunerchords

import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.TuningPreset
import com.example.guitartunerchords.ui.instrument.HeadstockLayout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiTest {
    @get:Rule(order = 0) val permission: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)
    @get:Rule(order = 1) val compose = createAndroidComposeRule<MainActivity>()

    private fun button(label: Int) = compose.onNodeWithContentDescription(compose.activity.getString(label))

    private fun openOption(label: Int) {
        button(R.string.tuner_options).performClick()
        compose.onNodeWithText(compose.activity.getString(label)).performClick()
    }

    private fun key(note: String) = compose.onNodeWithContentDescription("$note,", substring = true)

    private fun fretboardNote(note: String, string: Int, fret: Int) = compose.onNodeWithContentDescription(
        compose.activity.getString(R.string.fretboard_position_description, note, string, fret)
    )

    private fun assertFretboardSummary(text: String) {
        compose.onNodeWithTag("fretboard_summary").assertIsDisplayed()
            .assert(hasText(text) or hasAnyDescendant(hasText(text)))
    }

    @Test fun tunerScreenIsInitialDestination() {
        val label = compose.activity.getString(R.string.tab_tuner)
        compose.onNode(hasText(label) and hasClickAction()).assertIsSelected()
        button(R.string.tuner_options).assertIsDisplayed()
        button(R.string.piano).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.guitar_six)).assertDoesNotExist()
        compose.onNodeWithTag("tuner_meter").assertHeightIsAtLeast(122.dp)
    }

    @Test fun headstockChangesOnTheTunerAndSurvivesRecreation() {
        fun choose(style: String) {
            button(R.string.tuner_options).performClick()
            compose.onNodeWithTag("choose_$style").performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithTag("headstock_$style").fetchSemanticsNodes().isNotEmpty()
            }
        }
        try {
            choose("inline")
            compose.activityRule.scenario.recreate()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithTag("headstock_inline").fetchSemanticsNodes().isNotEmpty()
            }
            button(R.string.tuner_options).performClick()
            compose.onNodeWithTag("choose_inline").assertIsSelected()
            compose.onNodeWithTag("choose_classic").assertIsNotSelected()
            compose.onNodeWithText(compose.activity.getString(R.string.done)).performClick()
        } finally {
            choose("classic")
        }
    }

    @Test fun referenceCanBeReplayedAndAutomaticTuningRestored() {
        val sixth = compose.onNodeWithTag("tuner_string_6")
        val neck = compose.onNodeWithTag("tuner_strings")
        val bottom = neck.fetchSemanticsNode().boundsInWindow.bottom
        sixth.performClick().assertIsSelected()
        org.junit.Assert.assertEquals(bottom, neck.fetchSemanticsNode().boundsInWindow.bottom, 1f)
        compose.onNodeWithTag("reference_playing").assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.frequency_hz, 82.40689)).assertIsDisplayed()
        sixth.performClick()
        compose.onNodeWithTag("tuner_string_1").performClick().assertIsSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.frequency_hz, 329.62756)).assertIsDisplayed()
        compose.onNodeWithTag("auto_string").performClick()
        org.junit.Assert.assertEquals(bottom, neck.fetchSemanticsNode().boundsInWindow.bottom, 1f)
        compose.onNodeWithTag("tuner_string_1").assertIsNotSelected()
        compose.onNodeWithTag("reference_playing").assertDoesNotExist()
    }

    @Test fun touchOnTheDrawingPlaysTheActualDropDString() {
        openOption(R.string.tuning_mode)
        compose.onNodeWithText(compose.activity.getString(R.string.preset_drop_d)).performClick()
        val density = compose.density.density
        compose.onNodeWithTag("tuner_strings").performTouchInput {
            val layout = HeadstockLayout(InstrumentTunings.standardGuitar, TuningPreset.DROP_D.strings,
                false, false, width / density, height / density)
            val peg = layout.pegs.first { it.string.number == 6 }
            click(androidx.compose.ui.geometry.Offset(
                (layout.centerX + peg.nutX * layout.scale) * density,
                (layout.top + HeadstockLayout.NUT_Y * layout.scale) * density
            ))
        }
        compose.onNodeWithTag("tuner_string_6").assertIsSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.frequency_hz, 73.41619)).assertIsDisplayed()
    }

    @Test fun instrumentSelectionReplacesTheEntireStringLayout() {
        fun select(label: Int) {
            openOption(R.string.instrument_profile)
            val option = compose.activity.getString(label)
            compose.onNodeWithTag("tuner_choices").performScrollToNode(hasText(option))
            compose.onNodeWithText(option).performClick()
        }
        select(R.string.guitar_eight)
        (1..8).forEach { compose.onNodeWithTag("tuner_string_$it").assertIsDisplayed() }
        compose.onNodeWithTag("tuner_string_9").assertDoesNotExist()
        select(R.string.ukulele_label)
        compose.onNodeWithTag("tuner_string_5").assertDoesNotExist()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.string_target, 4, "G4")).assertIsDisplayed()
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.string_target, 3, "C4")).assertIsDisplayed()
        select(R.string.voice_mode)
        compose.onNodeWithTag("voice_visualizer").assertIsDisplayed()
        compose.onNodeWithTag("tuner_string_1").assertDoesNotExist()
        compose.onNodeWithTag("choose_classic").assertDoesNotExist()
        select(R.string.guitar_six)
        compose.onNodeWithTag("tuner_string_6").assertIsDisplayed()
    }

    @Test fun pianoOpensFullscreenFromPickerAndAgainFromTuner() {
        button(R.string.tuner_options).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.instrument_profile)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.piano)).performClick()
        assertPianoFullscreen()
        pressBack()
        button(R.string.piano_fullscreen).assertIsDisplayed()
        button(R.string.back).performClick()
        button(R.string.tuner_options).assertIsDisplayed()
        button(R.string.piano).performClick()
        assertPianoFullscreen()
    }

    private fun assertPianoFullscreen() {
        compose.onNodeWithTag("piano_keys").assertIsDisplayed()
        button(R.string.piano_exit_fullscreen).assertIsDisplayed()
        compose.waitUntil(5_000) {
            compose.runOnIdle {
                val insets = ViewCompat.getRootWindowInsets(compose.activity.window.decorView)
                insets != null && !insets.isVisible(WindowInsetsCompat.Type.statusBars()) &&
                    !insets.isVisible(WindowInsetsCompat.Type.navigationBars())
            }
        }
    }

    @Test fun pianoPlaysNotesAndKeepsOctaveInFullscreen() {
        button(R.string.piano).performClick()
        compose.onNodeWithContentDescription("A4,", substring = true).performTouchInput {
            click(percentOffset(.5f, .85f))
        }
        compose.onNodeWithText("A4").assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.piano_octave_one)).assertIsDisplayed()
        compose.onNodeWithContentDescription("F♯4,", substring = true).performTouchInput { click() }
        compose.onNodeWithText("F♯4").assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.frequency_hz, 369.9944)).assertDoesNotExist()
        button(R.string.piano_octave_up).performClick()
        compose.onNodeWithContentDescription("C5,", substring = true).assertIsDisplayed()
        button(R.string.piano_exit_fullscreen).performClick()
        compose.onNodeWithTag("piano_keys").assertIsDisplayed()
        key("C5").assertIsDisplayed()
        button(R.string.piano_octave_down).performClick()
        button(R.string.piano_fullscreen).performClick()
        compose.onNodeWithContentDescription("C4,", substring = true).assertIsDisplayed()
    }

    @Test fun pianoZoomResizesKeysSurvivesReopeningAndResetsToAuto() {
        fun waitForCount(count: Int) {
            val label = compose.activity.getString(R.string.piano_white_keys, count)
            compose.waitUntil(5_000) { compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty() }
        }
        fun keyWidth() = key("C4").fetchSemanticsNode().boundsInWindow.width
        button(R.string.piano).performClick()
        val initial = if (compose.onAllNodesWithContentDescription("D5,", substring = true)
                .fetchSemanticsNodes().isEmpty()) 8 else 15
        val width = keyWidth()
        try {
            button(R.string.piano_zoom_in).performClick()
            waitForCount(initial - 1)
            compose.onNodeWithText(compose.activity.getString(R.string.piano_octave_one)).assertIsDisplayed()
            org.junit.Assert.assertTrue(keyWidth() > width)
            val sharp = key("F♯4")
            sharp.performTouchInput { down(center) }
            sharp.assertIsSelected()
            sharp.performTouchInput { up() }
            sharp.assertIsNotSelected()
            button(R.string.piano_range_up).performClick()
            key("C4").assertDoesNotExist()
            key("C5").assertIsDisplayed()
            button(R.string.piano_range_down).performClick()
            key("C4").assertIsDisplayed()
            button(R.string.piano_exit_fullscreen).performClick()
            button(R.string.back).performClick()
            // Recreate immediately, even if Compose hasn't disposed the collapsed piano yet.
            compose.activityRule.scenario.recreate()
            button(R.string.piano).performClick()
            waitForCount(initial - 1)
            assertPianoFullscreen()
            button(R.string.piano_zoom_out).performClick()
            waitForCount(initial)
            button(R.string.piano_zoom_out).performClick()
            waitForCount(initial + 1)
            org.junit.Assert.assertTrue(keyWidth() < width)
        } finally {
            button(R.string.piano_zoom_auto).performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithContentDescription(compose.activity.getString(R.string.piano_octave_up))
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        org.junit.Assert.assertEquals(width, keyWidth(), 1f)
    }

    @Test fun pianoCannotGoPastTheEndsOfTheKeyboard() {
        button(R.string.piano).performClick()
        button(R.string.piano_octave_down).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.piano_octave_small)).assertIsDisplayed()
        repeat(3) { button(R.string.piano_octave_down).performClick() }
        compose.onNodeWithText(compose.activity.getString(R.string.piano_octave_subcontra)).assertIsDisplayed()
        button(R.string.piano_octave_down).assertIsNotEnabled()
        compose.onNodeWithContentDescription("A0,", substring = true).assertIsDisplayed()
        repeat(7) { button(R.string.piano_octave_up).performClick() }
        button(R.string.piano_octave_up).assertIsNotEnabled()
        key("C8").performTouchInput { click(percentOffset(.5f, .8f)) }
        compose.onNodeWithText(compose.activity.getString(R.string.piano_octave_five)).assertIsDisplayed()
    }

    @Test fun simultaneousTouchesKeepTheirOwnNotesInBothKeyboardModes() {
        button(R.string.piano).performClick()
        repeat(2) { pass ->
            if (pass == 1) button(R.string.piano_exit_fullscreen).performClick()
            val keys = compose.onNodeWithTag("piano_keys")
            keys.performTouchInput {
                down(0, percentOffset(.0625f, .80f))
                down(1, percentOffset(.3125f, .80f))
                down(2, percentOffset(.50f, .25f))
            }
            key("C4").assertIsSelected()
            key("E4").assertIsSelected()
            key("F♯4").assertIsSelected()
            keys.performTouchInput { up(1) }
            key("C4").assertIsSelected()
            key("E4").assertIsNotSelected()
            key("F♯4").assertIsSelected()
            keys.performTouchInput { moveTo(2, percentOffset(.6875f, .80f)) }
            key("F♯4").assertIsNotSelected()
            key("A4").assertIsSelected()
            key("C4").assertIsSelected()
            keys.performTouchInput { up(0); up(2) }
            key("C4").assertIsNotSelected()
            key("A4").assertIsNotSelected()
        }
    }

    @Test fun twoFingersOnOneKeyReleaseOnlyWhenBothLeave() {
        button(R.string.piano).performClick()
        val keys = compose.onNodeWithTag("piano_keys")
        keys.performTouchInput {
            down(0, percentOffset(.06f, .72f))
            down(1, percentOffset(.07f, .9f))
            up(0)
        }
        key("C4").assertIsSelected()
        keys.performTouchInput { cancel() }
        key("C4").assertIsNotSelected()
    }
    @Test fun tunerScreenOpensEarTraining() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.ear_training)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.ear_training_note_identification)).assertIsDisplayed()
    }
    @Test fun fretboardAllowsSelectingAScale() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        compose.onNodeWithTag("roots").assertIsDisplayed().assertHasClickAction()
            .assert(hasText(compose.activity.getString(R.string.fretboard_root)) and hasText("C"))
        val scale = compose.activity.getString(R.string.scale_minor_pentatonic)
        val picker = compose.onNodeWithTag("scales")
        val options = compose.onNodeWithTag("scale_options")
        val option = compose.onNode(hasText(scale) and hasAnyAncestor(hasTestTag("scale_options")))
        picker.assertIsDisplayed().assert(hasText(compose.activity.getString(R.string.fretboard_scale))).performClick()
        options.performScrollToNode(hasText(scale))
        option.performClick()
        options.assertDoesNotExist()
        picker.assertIsDisplayed().assert(hasText(scale)).performClick()
        options.performScrollToNode(hasText(scale))
        option.assertIsSelected()
    }

    @Test fun fretboardKeepsSixthStringAndNoteDetailsVisible() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        val open = fretboardNote("E2", 6, 0)
        open.assertIsDisplayed()
        assertFretboardSummary(compose.activity.getString(R.string.fretboard_hint))
        open.performClick().assertIsSelected()
        assertFretboardSummary(compose.activity.getString(
            R.string.fretboard_selected_note_values, "E2", 6, 0, "3", 82.40689, 40
        ))
        fretboardNote("F2", 6, 1).assertIsDisplayed().performClick().assertIsSelected()
        open.assertIsDisplayed().assertIsNotSelected()
        assertFretboardSummary(compose.activity.getString(
            R.string.fretboard_selected_note_values, "F2", 6, 1, "4", 87.30706, 41
        ))
    }

    @Test fun fretboardKeepsEighthStringAndNoteDetailsVisible() {
        openOption(R.string.instrument_profile)
        val guitar = compose.activity.getString(R.string.guitar_eight)
        compose.onNodeWithTag("tuner_choices").performScrollToNode(hasText(guitar))
        compose.onNodeWithText(guitar).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        compose.onNodeWithText(guitar, substring = true).assertIsDisplayed()
        val open = fretboardNote("F♯1", 8, 0)
        open.assertIsDisplayed()
        assertFretboardSummary(compose.activity.getString(R.string.fretboard_hint))
        open.performClick().assertIsSelected()
        assertFretboardSummary(compose.activity.getString(
            R.string.fretboard_selected_note_values, "F♯1", 8, 0, "♭5", 46.24930, 30
        ))
    }

    @Test fun fretboardSelectsOpenAndFrettedNotesWithoutLockingTheTuner() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        fretboardNote("E4", 1, 0).performClick().assertIsSelected()
        fretboardNote("F4", 1, 1).performClick().assertIsSelected()
        fretboardNote("E4", 1, 0).assertIsNotSelected()
        compose.onNodeWithText(compose.activity.getString(R.string.tab_tuner)).performClick()
        compose.onNodeWithTag("tuner_string_1").assertIsNotSelected()
    }

    @Test fun chordsScreenShowsSearch() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_chords)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.search_chords)).assertIsDisplayed()
    }

    private fun chooseInstrument(label: Int) {
        openOption(R.string.instrument_profile)
        val choice = hasText(compose.activity.getString(label))
        compose.onNodeWithTag("tuner_choices").performScrollToNode(choice)
        compose.onNode(choice and hasAnyAncestor(hasTestTag("tuner_choices"))).performClick()
    }

    @Test fun pianoScalesFollowTheRootAndOctaveAndKeepGuitarTuning() {
        openOption(R.string.tuning_mode)
        compose.onNodeWithText(compose.activity.getString(R.string.preset_drop_d)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        chooseInstrument(R.string.piano)
        val keys = compose.onNodeWithTag("compact_piano")
        key("E4").assertIsSelected()
        key("F♯4").assertIsNotSelected()
        keys.performTouchInput { click(percentOffset(.3125f, .8f)) }
        assertFretboardSummary(compose.activity.getString(
            R.string.fretboard_piano_note_values, "E4", "3", 329.62756, 64
        ))
        compose.onNodeWithTag("roots").performClick()
        compose.onNode(hasText("D") and hasAnyAncestor(hasTestTag("root_options"))).performClick()
        key("F♯4").assertIsSelected()
        key("F4").assertIsNotSelected()
        val f = compose.onNode(hasText("F") and hasAnyAncestor(hasTestTag("scale_notes")))
        f.assertDoesNotExist()
        compose.onNodeWithText(compose.activity.getString(R.string.fretboard_all_notes)).performClick()
        f.assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.fretboard_selected_scale)).performClick()
        button(R.string.piano_octave_up).performClick()
        key("F♯5").assertIsSelected()
        assertFretboardSummary(compose.activity.getString(R.string.fretboard_piano_hint))
        compose.onNodeWithText(compose.activity.getString(R.string.tab_tuner)).performClick()
        button(R.string.tuner_options).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.preset_drop_d)).assertIsDisplayed()
    }

    @Test fun pianoChordsShareTheInstrumentAndCanSwitchBackToStrings() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_chords)).performClick()
        chooseInstrument(R.string.piano)
        compose.onNodeWithTag("chord_c-major").performClick()
        compose.onNodeWithTag("piano_chord_notes").assert(hasText("C4 · E4 · G4", substring = true))
        listOf("C4", "E4", "G4").forEach { key(it).assertIsSelected() }
        key("D4").assertIsNotSelected()
        compose.onNodeWithTag("compact_piano").performTouchInput { click(percentOffset(.1875f, .8f)) }
        key("D4").assertIsSelected()
        compose.onNodeWithTag("piano_play_chord").performScrollTo().performClick()
        key("D4").assertIsNotSelected()
        button(R.string.close).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        compose.onNodeWithTag("compact_piano").assertIsDisplayed()
        chooseInstrument(R.string.guitar_six)
        compose.onNodeWithTag("compact_piano").assertDoesNotExist()
        fretboardNote("E2", 6, 0).assertIsDisplayed()
    }
}
