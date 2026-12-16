package com.bigrzz.xdadsp.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bigrzz.xdadsp.dsp.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.settingsDataStore by preferencesDataStore(name = "xda-dsp-settings")

class SettingsStore(private val context: Context) {
    private val key = stringPreferencesKey("settings-v1")
    private val json = Json { ignoreUnknownKeys = true }

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) {
                _error.value = "Saved settings could not be read: ${error.message ?: "storage error"}"
                emit(androidx.datastore.preferences.core.emptyPreferences())
            }
            else throw error
        }
        .map { preferences ->
            val value = preferences[key] ?: return@map AppSettings()
            try {
                json.decodeFromString<AppSettings>(value)
            } catch (error: SerializationException) {
                _error.value = "Saved settings could not be decoded; defaults are in use."
                AppSettings()
            }
        }

    suspend fun save(settings: AppSettings) {
        context.settingsDataStore.edit { preferences ->
            preferences[key] = json.encodeToString(AppSettings.serializer(), settings)
        }
        _error.value = null
    }
}
