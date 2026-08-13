package com.example.guitartunerchords.capo

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.example.guitartunerchords.core.music.CapoAdvisor
import com.example.guitartunerchords.core.music.ChordParseResult
import com.example.guitartunerchords.core.music.ChordProgressionParser
import com.example.guitartunerchords.core.music.PitchClass
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CapoUiState(
    val input: String,
    val parseResult: ChordParseResult,
    val openFormRoots: Set<PitchClass>,
    val allowBarre: Boolean,
    val maxCapoFret: Int,
    val selectedCapoFret: Int?
) {
    val suggestions get() = if (parseResult.isValid) {
        CapoAdvisor.rankSuggestions(parseResult.chords, openFormRoots, allowBarre, maxCapoFret)
    } else emptyList()
}

class CapoViewModel(private val savedStateHandle: SavedStateHandle) : ViewModel() {
    private val _state = MutableStateFlow(createState())
    val state: StateFlow<CapoUiState> = _state.asStateFlow()

    fun updateInput(input: String) = update(input = input)
    fun toggleOpenForm(root: PitchClass) = update(openFormRoots = _state.value.openFormRoots.toggle(root))
    fun setAllowBarre(allowBarre: Boolean) = update(allowBarre = allowBarre)
    fun setMaxCapoFret(maxCapoFret: Int) = update(maxCapoFret = maxCapoFret)
    fun selectCapo(capoFret: Int) = update(selectedCapoFret = capoFret, preserveSelected = true)

    private fun update(
        input: String = _state.value.input,
        openFormRoots: Set<PitchClass> = _state.value.openFormRoots,
        allowBarre: Boolean = _state.value.allowBarre,
        maxCapoFret: Int = _state.value.maxCapoFret,
        selectedCapoFret: Int? = _state.value.selectedCapoFret,
        preserveSelected: Boolean = false
    ) {
        val parseResult = ChordProgressionParser.parse(input)
        val suggestions = if (parseResult.isValid) {
            CapoAdvisor.rankSuggestions(parseResult.chords, openFormRoots, allowBarre, maxCapoFret)
        } else emptyList()
        val selected = if (preserveSelected && suggestions.any { it.capoFret == selectedCapoFret }) selectedCapoFret
        else suggestions.firstOrNull()?.capoFret
        val next = CapoUiState(input, parseResult, openFormRoots, allowBarre, maxCapoFret, selected)
        _state.value = next
        savedStateHandle[INPUT] = next.input
        savedStateHandle[OPEN_FORMS] = ArrayList(next.openFormRoots.map(PitchClass::name))
        savedStateHandle[ALLOW_BARRE] = next.allowBarre
        savedStateHandle[MAX_CAPO] = next.maxCapoFret
        savedStateHandle[SELECTED_CAPO] = next.selectedCapoFret
    }

    private fun createState(): CapoUiState {
        val input = savedStateHandle[INPUT] ?: "D A Bm G"
        val forms = (savedStateHandle.get<ArrayList<String>>(OPEN_FORMS) ?: ArrayList(CapoAdvisor.defaultOpenFormRoots.map(PitchClass::name)))
            .mapNotNull { runCatching { PitchClass.valueOf(it) }.getOrNull() }
            .toSet()
        val allowBarre = savedStateHandle[ALLOW_BARRE] ?: true
        val maxCapo = (savedStateHandle[MAX_CAPO] ?: 12).coerceIn(0, 12)
        val parsed = ChordProgressionParser.parse(input)
        val suggestions = if (parsed.isValid) CapoAdvisor.rankSuggestions(parsed.chords, forms, allowBarre, maxCapo) else emptyList()
        val storedSelection: Int? = savedStateHandle[SELECTED_CAPO]
        return CapoUiState(input, parsed, forms, allowBarre, maxCapo, storedSelection?.takeIf { selected -> suggestions.any { it.capoFret == selected } } ?: suggestions.firstOrNull()?.capoFret)
    }

    private fun Set<PitchClass>.toggle(root: PitchClass): Set<PitchClass> =
        if (root in this) this - root else this + root

    private companion object {
        const val INPUT = "capo_input"
        const val OPEN_FORMS = "capo_open_forms"
        const val ALLOW_BARRE = "capo_allow_barre"
        const val MAX_CAPO = "capo_max_fret"
        const val SELECTED_CAPO = "capo_selected_fret"
    }
}
