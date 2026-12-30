package com.example.guitartunerchords.fretboard

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.guitartunerchords.core.music.PitchClass
import com.example.guitartunerchords.core.music.ScaleType
import com.example.guitartunerchords.piano.PianoKeyboard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FretboardDisplayMode { ALL_NOTES, SCALE }

data class FretboardUiState(
    val root: PitchClass = PitchClass.C,
    val scaleType: ScaleType = ScaleType.MAJOR,
    val displayMode: FretboardDisplayMode = FretboardDisplayMode.SCALE,
    val fretCount: Int = DEFAULT_FRET_COUNT,
    val selectedStringNumber: Int? = null,
    val selectedFret: Int? = null,
    val pianoOctave: Int = 4,
    val selectedPianoMidi: Int? = null
) {
    companion object { const val DEFAULT_FRET_COUNT = 15 }
}

/** Keeps the controls and selected position through Activity recreation without UI-side logic. */
class FretboardViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {
    private val _state = MutableStateFlow(
        FretboardUiState(
            root = savedStateHandle[ROOT] ?: PitchClass.C,
            scaleType = savedStateHandle[SCALE] ?: ScaleType.MAJOR,
            displayMode = savedStateHandle[DISPLAY_MODE] ?: FretboardDisplayMode.SCALE,
            fretCount = savedStateHandle[FRET_COUNT] ?: FretboardUiState.DEFAULT_FRET_COUNT,
            selectedStringNumber = savedStateHandle[SELECTED_STRING],
            selectedFret = savedStateHandle[SELECTED_FRET],
            pianoOctave = savedStateHandle[PIANO_OCTAVE] ?: 4,
            selectedPianoMidi = savedStateHandle[PIANO_MIDI]
        )
    )
    val state: StateFlow<FretboardUiState> = _state.asStateFlow()

    fun selectRoot(root: PitchClass) = update { it.copy(root = root) }
    fun selectScale(scaleType: ScaleType) = update { it.copy(scaleType = scaleType) }
    fun selectDisplayMode(displayMode: FretboardDisplayMode) = update { it.copy(displayMode = displayMode) }
    fun selectFretCount(fretCount: Int) = update { it.copy(fretCount = fretCount.coerceIn(12, 24)) }
    fun selectPosition(stringNumber: Int, fret: Int) = update {
        it.copy(selectedStringNumber = stringNumber, selectedFret = fret)
    }
    fun selectPianoOctave(octave: Int) = update {
        it.copy(pianoOctave = octave.coerceIn(PianoKeyboard.OCTAVES), selectedPianoMidi = null)
    }
    fun selectPianoNote(midi: Int) = update { it.copy(selectedPianoMidi = midi) }

    private fun update(transform: (FretboardUiState) -> FretboardUiState) {
        val next = transform(_state.value)
        _state.value = next
        savedStateHandle[ROOT] = next.root
        savedStateHandle[SCALE] = next.scaleType
        savedStateHandle[DISPLAY_MODE] = next.displayMode
        savedStateHandle[FRET_COUNT] = next.fretCount
        savedStateHandle[SELECTED_STRING] = next.selectedStringNumber
        savedStateHandle[SELECTED_FRET] = next.selectedFret
        savedStateHandle[PIANO_OCTAVE] = next.pianoOctave
        savedStateHandle[PIANO_MIDI] = next.selectedPianoMidi
    }

    private companion object {
        const val ROOT = "fretboard_root"
        const val SCALE = "fretboard_scale"
        const val DISPLAY_MODE = "fretboard_display_mode"
        const val FRET_COUNT = "fretboard_fret_count"
        const val SELECTED_STRING = "fretboard_selected_string"
        const val SELECTED_FRET = "fretboard_selected_fret"
        const val PIANO_OCTAVE = "fretboard_piano_octave"
        const val PIANO_MIDI = "fretboard_piano_midi"
    }
}
