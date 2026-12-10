package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "nexora_prefs")

class ThemePreferences(private val context: Context) {
    private val darkThemeKey = booleanPreferencesKey("dark_theme")
    private val preferredLanguageKey = stringPreferencesKey("preferred_language")

    val darkThemeFlow: Flow<Boolean> = context.nexoraDataStore.data.map { prefs ->
        prefs[darkThemeKey] ?: true
    }

    val preferredLanguageFlow: Flow<String> = context.nexoraDataStore.data.map { prefs ->
        prefs[preferredLanguageKey] ?: "English"
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.nexoraDataStore.edit { prefs ->
            prefs[darkThemeKey] = isDark
        }
    }

    suspend fun setPreferredLanguage(language: String) {
        context.nexoraDataStore.edit { prefs ->
            prefs[preferredLanguageKey] = language
        }
    }
}
