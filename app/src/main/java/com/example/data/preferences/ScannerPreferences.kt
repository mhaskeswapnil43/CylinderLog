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

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scanner_settings")

data class ScannerSettings(
    val continuousScan: Boolean = true,
    val hapticFeedback: Boolean = true,
    val lastMaterial: String = ""
)

class ScannerPreferences(private val context: Context) {

    private object Keys {
        val CONTINUOUS_SCAN = booleanPreferencesKey("continuous_scan")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val LAST_MATERIAL = stringPreferencesKey("last_material")
    }

    val settingsFlow: Flow<ScannerSettings> = context.dataStore.data.map { prefs ->
        ScannerSettings(
            continuousScan = prefs[Keys.CONTINUOUS_SCAN] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            lastMaterial = prefs[Keys.LAST_MATERIAL] ?: ""
        )
    }

    suspend fun setContinuousScan(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONTINUOUS_SCAN] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setLastMaterial(material: String) {
        context.dataStore.edit { it[Keys.LAST_MATERIAL] = material }
    }
}
