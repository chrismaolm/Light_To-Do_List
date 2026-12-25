package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.searchHistoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "qingdan_search_history"
)

class SearchHistoryStore(context: Context) {

    private val dataStore = context.applicationContext.searchHistoryDataStore

    val historyFlow: Flow<List<String>> = dataStore.data.map { prefs ->
        decodeHistory(prefs[KEY_HISTORY])
    }

    suspend fun addQuery(rawQuery: String) {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return
        dataStore.edit { prefs ->
            val current = decodeHistory(prefs[KEY_HISTORY])
            val updated = (listOf(clean) + current.filterNot {
                it.equals(clean, ignoreCase = true)
            }).take(MAX_HISTORY_ITEMS)
            prefs[KEY_HISTORY] = encodeHistory(updated)
        }
    }

    suspend fun removeQuery(query: String) {
        dataStore.edit { prefs ->
            val current = decodeHistory(prefs[KEY_HISTORY])
            val updated = current.filterNot { it == query }
            prefs[KEY_HISTORY] = encodeHistory(updated)
        }
    }

    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_HISTORY)
        }
    }

    private fun decodeHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val value = array.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeHistory(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    private companion object {
        val KEY_HISTORY = stringPreferencesKey("history_list")
        const val MAX_HISTORY_ITEMS = 10
    }
}
