@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.guitartunerchords.capo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.AccidentalPreference
import com.example.guitartunerchords.core.music.CapoAdvisor
import com.example.guitartunerchords.core.music.CapoSuggestion
import com.example.guitartunerchords.core.music.PitchClass

@Composable
fun CapoScreen(
    useFlats: Boolean,
    onBack: () -> Unit,
    viewModel: CapoViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val accidental = if (useFlats) AccidentalPreference.FLATS else AccidentalPreference.SHARPS
    val selected = state.suggestions.firstOrNull { it.capoFret == state.selectedCapoFret }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            TopAppBar(
                title = { Text(stringResource(R.string.capo_tool)) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } }
            )
        }
        item {
            Text(stringResource(R.string.capo_instruction), style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = state.input,
                onValueChange = viewModel::updateInput,
                label = { Text(stringResource(R.string.capo_chords)) },
                supportingText = { Text(stringResource(R.string.capo_input_hint)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
        }
        item {
            Text(stringResource(R.string.capo_open_forms), style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CapoAdvisor.defaultOpenFormRoots.sortedBy(PitchClass::semitonesFromC)) { root ->
                    FilterChip(
                        selected = root in state.openFormRoots,
                        onClick = { viewModel.toggleOpenForm(root) },
                        label = { Text(root.display(accidental)) }
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.capo_barre), modifier = Modifier.weight(1f))
                FilterChip(
                    selected = state.allowBarre,
                    onClick = { viewModel.setAllowBarre(!state.allowBarre) },
                    label = { Text(stringResource(if (state.allowBarre) R.string.enabled else R.string.disabled)) }
                )
            }
            Text(stringResource(R.string.capo_max_fret), style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf(5, 7, 9, 12)) { fret ->
                    FilterChip(state.maxCapoFret == fret, { viewModel.setMaxCapoFret(fret) }, { Text(fret.toString()) })
                }
            }
        }
        if (state.parseResult.invalidTokens.isNotEmpty()) {
            item { Text(stringResource(R.string.capo_parse_error, state.parseResult.invalidTokens.joinToString(", ")), color = MaterialTheme.colorScheme.error) }
        } else if (state.parseResult.chords.isEmpty()) {
            item { Text(stringResource(R.string.capo_enter_chords)) }
        } else if (state.suggestions.isEmpty()) {
            item { Text(stringResource(R.string.capo_no_suggestions)) }
        } else {
            item { Text(stringResource(R.string.capo_suggestions), style = MaterialTheme.typography.titleMedium) }
            items(state.suggestions, key = { it.capoFret }) { suggestion ->
                CapoSuggestionCard(
                    suggestion = suggestion,
                    selected = suggestion == selected,
                    accidental = accidental,
                    onClick = { viewModel.selectCapo(suggestion.capoFret) }
                )
            }
        }
    }
}

@Composable
private fun CapoSuggestionCard(
    suggestion: CapoSuggestion,
    selected: Boolean,
    accidental: AccidentalPreference,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(R.string.capo_suggestion_title, suggestion.capoFret),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
            Text(stringResource(R.string.capo_suggestion_score, suggestion.openFormCount, suggestion.barreFormCount))
            suggestion.forms.forEach { form ->
                val label = "${form.soundingChord.display(accidental)} → ${form.playedForm.display(accidental)}"
                Text(
                    label,
                    color = if (form.usesOpenForm) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
