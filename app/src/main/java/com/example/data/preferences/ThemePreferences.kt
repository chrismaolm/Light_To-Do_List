package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.TaskSort
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "qingdan_prefs")

class ThemePreferences(private val context: Context) {

    private val dataStore = context.applicationContext.appDataStore

    val themeModeFlow: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.fromName(prefs[KEY_THEME_MODE])
    }

    val sortModeFlow: Flow<TaskSort> = dataStore.data.map { prefs ->
        TaskSort.fromName(prefs[KEY_SORT_MODE])
    }

    val hasSeenGuideFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_HAS_SEEN_GUIDE] ?: false
    }

    suspend fun readInitialThemeMode(): ThemeMode =
        themeModeFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setSortMode(sort: TaskSort) {
        dataStore.edit { prefs ->
            prefs[KEY_SORT_MODE] = sort.name
        }
    }

    suspend fun markGuideSeen() {
        dataStore.edit { prefs ->
            prefs[KEY_HAS_SEEN_GUIDE] = true
        }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_SORT_MODE = stringPreferencesKey("sort_mode")
        val KEY_HAS_SEEN_GUIDE = booleanPreferencesKey("has_seen_guide")
    }
}
