package com.example.securenotes.shared.search.data

import android.content.SharedPreferences
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentSearchesManager @Inject constructor(
    private val prefs: SharedPreferences
) {
    fun getRecentSearches(): List<String> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return raw.split(SEPARATOR).filter { it.isNotBlank() }
    }

    fun addSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val current = getRecentSearches().toMutableList()
        current.remove(trimmed)
        current.add(0, trimmed)
        val capped = current.take(MAX_RECENT)
        prefs.edit().putString(KEY, capped.joinToString(SEPARATOR)).apply()
    }

    fun clearAll() {
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val KEY = "recent_searches"
        private const val SEPARATOR = "\u001F" // unit separator
        private const val MAX_RECENT = 5
    }
}
