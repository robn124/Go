package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sawtDataStore: DataStore<Preferences> by preferencesDataStore(name = "sawt_prefs")

data class UserPreferences(
    val hasStarted: Boolean = false,
    val selectedDialectCode: String = "ar-IQ",
    val selectedVoiceName: String = "Kore",
    val selectedToneId: String = "natural",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_STARTED = booleanPreferencesKey("has_started")
        val DIALECT_CODE = stringPreferencesKey("selected_dialect_code")
        val VOICE_NAME = stringPreferencesKey("selected_voice_name")
        val TONE_ID = stringPreferencesKey("selected_tone_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.sawtDataStore.data.map { prefs ->
        UserPreferences(
            hasStarted = prefs[Keys.HAS_STARTED] ?: false,
            selectedDialectCode = prefs[Keys.DIALECT_CODE] ?: "ar-IQ",
            selectedVoiceName = prefs[Keys.VOICE_NAME] ?: "Kore",
            selectedToneId = prefs[Keys.TONE_ID] ?: "natural",
        )
    }

    suspend fun setHasStarted(started: Boolean) {
        context.sawtDataStore.edit { it[Keys.HAS_STARTED] = started }
    }

    suspend fun setDialectCode(code: String) {
        context.sawtDataStore.edit { it[Keys.DIALECT_CODE] = code }
    }

    suspend fun setVoiceName(name: String) {
        context.sawtDataStore.edit { it[Keys.VOICE_NAME] = name }
    }

    suspend fun setToneId(toneId: String) {
        context.sawtDataStore.edit { it[Keys.TONE_ID] = toneId }
    }
}
