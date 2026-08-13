package com.example.guitartunerchords.favorites

import android.content.Context
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
private val Context.favoritesStore by preferencesDataStore("favorites")
class FavoritesRepository(private val context: Context) {
    private val key = stringSetPreferencesKey("chord_ids")
    val ids: Flow<Set<String>> = context.favoritesStore.data.map { it[key] ?: emptySet() }
    suspend fun toggle(id: String) = context.favoritesStore.edit { p -> p[key] = (p[key] ?: emptySet()).let { if (id in it) it - id else it + id } }
}
