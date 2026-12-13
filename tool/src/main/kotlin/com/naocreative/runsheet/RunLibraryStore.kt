package com.naocreative.runsheet

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

internal class RunLibraryStore(private val store: DataStore<Preferences>) {
    private val libraryKey = stringPreferencesKey("run_library_v2")
    private val legacyKey = stringPreferencesKey("run_sheet_v1")
    private val json = Json { ignoreUnknownKeys = true }

    val libraries = store.data.map(::read)

    suspend fun migrate() {
        store.edit { preferences ->
            if (preferences[libraryKey] == null && preferences[legacyKey] != null) {
                preferences[libraryKey] = json.encodeToString(read(preferences))
                preferences.remove(legacyKey)
            }
        }
    }

    suspend fun update(change: (RunLibrary) -> RunLibrary): RunLibrary =
        read(store.edit { preferences ->
            val previous = read(preferences)
            val updated = change(previous)
            if (updated != previous || preferences[legacyKey] != null) {
                preferences[libraryKey] = json.encodeToString(updated)
                preferences.remove(legacyKey)
            }
        })

    private fun read(preferences: Preferences): RunLibrary {
        preferences[libraryKey]?.let { return json.decodeFromString<RunLibrary>(it) }
        preferences[legacyKey]?.let {
            return RunLibrary.fromSingleSheet(json.decodeFromString<RunSheet>(it))
        }
        return RunLibrary()
    }
}
