package com.ttttima.tmusic.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class TrackSort(val label: String) {
    DateAdded("Date added"),
    Title("Title"),
    Artist("Artist"),
    Duration("Duration"),
}

private val Context.dataStore by preferencesDataStore(name = "settings")

/** Small user preferences. Library data lives in Room, not here. */
class SettingsStore(private val context: Context) {
    private val sortKey = stringPreferencesKey("library_sort")
    private val extractorUpdateKey = longPreferencesKey("extractor_last_update")

    val librarySort: Flow<TrackSort> = context.dataStore.data.map { prefs ->
        prefs[sortKey]?.let { name -> TrackSort.entries.firstOrNull { it.name == name } } ?: TrackSort.DateAdded
    }

    suspend fun setLibrarySort(sort: TrackSort) {
        context.dataStore.edit { it[sortKey] = sort.name }
    }

    suspend fun lastExtractorUpdate(): Long = context.dataStore.data.first()[extractorUpdateKey] ?: 0L

    suspend fun setLastExtractorUpdate(time: Long) {
        context.dataStore.edit { it[extractorUpdateKey] = time }
    }
}
