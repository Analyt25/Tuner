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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.customTuningsStore by preferencesDataStore("custom_tunings")

class CustomTuningRepository(private val context: Context) {
    private val tuningsKey = stringPreferencesKey("items")
    private val defaultKey = stringPreferencesKey("default_id")

    val tunings: Flow<List<InstrumentTuning>> = context.customTuningsStore.data.map { preferences ->
        preferences[tuningsKey].orEmpty().split(';').mapNotNull(::decode)
    }
    val defaultId: Flow<String?> = context.customTuningsStore.data.map { it[defaultKey] }

    /** Read the id and its strings from the same snapshot at startup. */
    suspend fun defaultTuning(): InstrumentTuning? {
        val preferences = context.customTuningsStore.data.first()
        val id = preferences[defaultKey] ?: return null
        return preferences[tuningsKey].orEmpty().splitToSequence(';')
            .mapNotNull(::decode).firstOrNull { it.id == id }
    }

    suspend fun save(id: String? = null, name: String, notesText: String): InstrumentTuning {
        val notes = notesText.split(Regex("[\\s,]+")).filter(String::isNotBlank).map(::parseCustomNote)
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

}

/** Respect the octave boundary in enharmonic names such as C♭3 = B2. */
internal fun parseCustomNote(raw: String): MusicalNote {
    val match = requireNotNull(Regex("^([A-G])([#♯b♭]?)([0-7])$").matchEntire(raw.trim()))
    val natural = PitchClass.valueOf(match.groupValues[1])
    val offset = when (match.groupValues[2]) {
        "#", "♯" -> 1
        "b", "♭" -> -1
        else -> 0
    }
    val note = MusicTheoryService.transpose(MusicalNote(natural, match.groupValues[3].toInt()), offset)
    require(MusicTheoryService.frequencyFor(note) in 27.0..1500.0)
    return note
}
