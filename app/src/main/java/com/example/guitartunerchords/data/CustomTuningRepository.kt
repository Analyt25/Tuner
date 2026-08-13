package com.example.guitartunerchords.data

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.guitartunerchords.core.music.InstrumentString
import com.example.guitartunerchords.core.music.InstrumentTuning
import com.example.guitartunerchords.core.music.MusicTheoryService
import com.example.guitartunerchords.core.music.MusicalNote
import com.example.guitartunerchords.core.music.PitchClass
import java.util.Base64
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.customTuningsStore by preferencesDataStore("custom_tunings")

class CustomTuningRepository(private val context: Context) {
    private val tuningsKey = stringPreferencesKey("items")
    private val defaultKey = stringPreferencesKey("default_id")

    val tunings: Flow<List<InstrumentTuning>> = context.customTuningsStore.data.map { preferences ->
        preferences[tuningsKey].orEmpty().split(';').mapNotNull(::decode)
    }
    val defaultId: Flow<String?> = context.customTuningsStore.data.map { it[defaultKey] }

    suspend fun save(id: String? = null, name: String, notesText: String): InstrumentTuning {
        val notes = notesText.split(Regex("[\\s,]+")).filter(String::isNotBlank).map(::parseNote)
        require(notes.size in 1..12 && name.isNotBlank())
        val tuning = InstrumentTuning(
            id = id ?: UUID.randomUUID().toString(), name = name.trim(), isUserCreated = true,
            strings = notes.mapIndexed { index, note ->
                InstrumentString(notes.size - index, note, MusicTheoryService.frequencyFor(note))
            }
        )
        context.customTuningsStore.edit { preferences ->
            val items = preferences[tuningsKey].orEmpty().split(';').filter(String::isNotBlank).mapNotNull(::decode).toMutableList()
            val index = items.indexOfFirst { it.id == tuning.id }
            if (index >= 0) items[index] = tuning else items.add(tuning)
            preferences[tuningsKey] = items.joinToString(";", transform = ::encode)
        }
        return tuning
    }

    suspend fun duplicate(tuning: InstrumentTuning): InstrumentTuning = save(name = "${tuning.name} copy", notesText = notesText(tuning))
    suspend fun delete(id: String) = context.customTuningsStore.edit { preferences ->
        val remaining = preferences[tuningsKey].orEmpty().split(';').mapNotNull(::decode).filterNot { it.id == id }
        preferences[tuningsKey] = remaining.joinToString(";", transform = ::encode)
        if (preferences[defaultKey] == id) preferences.remove(defaultKey)
    }
    suspend fun setDefault(id: String) = context.customTuningsStore.edit { it[defaultKey] = id }

    fun notesText(tuning: InstrumentTuning): String = tuning.strings.joinToString(" ") { it.note.display().replace('♯', '#') }

    private fun encode(tuning: InstrumentTuning): String = listOf(tuning.id, Base64.getUrlEncoder().withoutPadding().encodeToString(tuning.name.toByteArray()), tuning.strings.joinToString(",") { MusicTheoryService.midiFor(it.note).toString() }).joinToString("~")
    private fun decode(raw: String): InstrumentTuning? = runCatching {
        val parts = raw.split("~")
        require(parts.size == 3)
        val name = String(Base64.getUrlDecoder().decode(parts[1]))
        val midis = parts[2].split(',').map(String::toInt)
        InstrumentTuning(parts[0], name, midis.mapIndexed { index, midi ->
            val note = MusicTheoryService.noteFromMidi(midi)
            InstrumentString(midis.size - index, note, MusicTheoryService.frequencyFor(note))
        }, true)
    }.getOrNull()

    private fun parseNote(raw: String): MusicalNote {
        val match = Regex("^([A-G])([#♯b♭]?)(-?\\d+)$").matchEntire(raw.trim()) ?: error("Invalid note")
        val pitch = when (match.groupValues[1] + match.groupValues[2].replace('♯', '#').replace('♭', 'b')) {
            "C" -> PitchClass.C; "C#", "Db" -> PitchClass.C_SHARP; "D" -> PitchClass.D; "D#", "Eb" -> PitchClass.D_SHARP; "E", "Fb" -> PitchClass.E; "F", "E#" -> PitchClass.F; "F#", "Gb" -> PitchClass.F_SHARP; "G" -> PitchClass.G; "G#", "Ab" -> PitchClass.G_SHARP; "A" -> PitchClass.A; "A#", "Bb" -> PitchClass.A_SHARP; "B", "Cb" -> PitchClass.B; else -> error("Invalid note")
        }
        return MusicalNote(pitch, match.groupValues[3].toInt())
    }
}
