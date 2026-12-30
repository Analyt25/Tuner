package com.example.guitartunerchords.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.guitartunerchords.R
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.InstrumentTunings
import com.example.guitartunerchords.core.music.TuningPreset

@Composable
internal fun instrumentLabel(instrument: InstrumentTuning): String = when (instrument.id) {
    InstrumentTunings.standardGuitar.id -> stringResource(R.string.guitar_six)
    InstrumentTunings.standardSevenStringGuitar.id -> stringResource(R.string.guitar_seven)
    InstrumentTunings.standardEightStringGuitar.id -> stringResource(R.string.guitar_eight)
    InstrumentTunings.standardBass.id -> stringResource(R.string.bass_four)
    InstrumentTunings.standardFiveStringBass.id -> stringResource(R.string.bass_five)
    InstrumentTunings.standardUkulele.id -> stringResource(R.string.ukulele_label)
    InstrumentTunings.voice.id -> stringResource(R.string.voice_mode)
    else -> instrument.name
}

@Composable
internal fun shortPresetLabel(preset: TuningPreset): String = when (preset) {
    TuningPreset.CHROMATIC -> stringResource(R.string.preset_chromatic)
    TuningPreset.STANDARD -> stringResource(R.string.preset_standard)
    TuningPreset.DROP_D -> "Drop D"
    TuningPreset.HALF_DOWN -> stringResource(R.string.tuning_half_short)
    TuningPreset.WHOLE_DOWN -> stringResource(R.string.tuning_whole_short)
    TuningPreset.OPEN_G -> "Open G"
    TuningPreset.OPEN_D -> "Open D"
    TuningPreset.DADGAD -> "DADGAD"
    TuningPreset.CUSTOM -> stringResource(R.string.tuning_custom_short)
}
