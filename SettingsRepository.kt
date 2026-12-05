package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.efecallDataStore: DataStore<Preferences> by preferencesDataStore(name = "efecall_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val HD_AUDIO = booleanPreferencesKey("hd_audio")
        val LOW_DATA = booleanPreferencesKey("low_data")
        val NOTIFICATIONS = booleanPreferencesKey("notifications")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DARK_MODE_SET = booleanPreferencesKey("dark_mode_set")
    }

    val settings: Flow<AppSettings> = context.applicationContext.efecallDataStore.data.map { prefs ->
        val darkSet = prefs[Keys.DARK_MODE_SET] ?: false
        AppSettings(
            hdAudio = prefs[Keys.HD_AUDIO] ?: true,
            lowDataMode = prefs[Keys.LOW_DATA] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS] ?: true,
            darkMode = if (darkSet) prefs[Keys.DARK_MODE] ?: false else null
        )
    }

    suspend fun setHdAudio(enabled: Boolean) {
        context.applicationContext.efecallDataStore.edit { it[Keys.HD_AUDIO] = enabled }
    }

    suspend fun setLowDataMode(enabled: Boolean) {
        context.applicationContext.efecallDataStore.edit { it[Keys.LOW_DATA] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.applicationContext.efecallDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun setDarkMode(dark: Boolean?) {
        context.applicationContext.efecallDataStore.edit { prefs ->
            if (dark == null) {
                prefs[Keys.DARK_MODE_SET] = false
            } else {
                prefs[Keys.DARK_MODE_SET] = true
                prefs[Keys.DARK_MODE] = dark
            }
        }
    }
}
