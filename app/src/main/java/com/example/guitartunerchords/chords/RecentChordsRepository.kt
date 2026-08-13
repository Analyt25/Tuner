package com.example.guitartunerchords.chords

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.recentChordStore by preferencesDataStore("recent_chords")
class RecentChordsRepository(private val context: Context) {
    private val key = stringPreferencesKey("ids")
    val ids: Flow<List<String>> = context.recentChordStore.data.map { it[key]?.split(',')?.filter(String::isNotBlank) ?: emptyList() }
    suspend fun opened(id: String) = context.recentChordStore.edit { prefs -> prefs[key] = (listOf(id) + (prefs[key]?.split(',') ?: emptyList()).filter { it != id }).take(12).joinToString(",") }
    suspend fun clear() = context.recentChordStore.edit { it.remove(key) }
}
