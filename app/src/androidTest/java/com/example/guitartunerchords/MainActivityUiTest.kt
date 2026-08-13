package com.example.guitartunerchords

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun tunerScreenIsInitialDestination() { compose.onNodeWithText(compose.activity.getString(R.string.start)).assertIsDisplayed() }
    @Test fun tunerScreenOpensEarTraining() {
        compose.onNodeWithContentDescription(compose.activity.getString(R.string.ear_training)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.ear_training_note_identification)).assertIsDisplayed()
    }
    @Test fun fretboardAllowsSelectingAScale() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_fretboard)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.fretboard_root)).assertIsDisplayed()
        compose.onNodeWithText(compose.activity.getString(R.string.scale_minor_pentatonic)).performClick().assertIsSelected()
    }
    @Test fun chordsScreenShowsSearch() {
        compose.onNodeWithText(compose.activity.getString(R.string.tab_chords)).performClick()
        compose.onNodeWithText(compose.activity.getString(R.string.search_chords)).assertIsDisplayed()
    }
}
