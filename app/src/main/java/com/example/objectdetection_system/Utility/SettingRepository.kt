package com.example.objectdetection_system.Utility

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 1. Create the DataStore Singleton (Must be at the top level of the file)
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "neural_link_settings")

class SettingsRepository(private val context: Context) {

    // 2. Define the exact keys for the database
    companion object {
        val HIGH_PRECISION_KEY = booleanPreferencesKey("high_precision")
        val OFFLINE_MODE_KEY = booleanPreferencesKey("offline_mode")
        val HAPTIC_FEEDBACK_KEY = booleanPreferencesKey("haptic_feedback")
        val BATTERY_OPT_KEY = booleanPreferencesKey("battery_optimization")
    }

    // 3. READ: Expose the data as continuous streams (Flows)
    // The "it[KEY] ?: true" part provides the default value if the app is launched for the first time.
    val highPrecisionFlow: Flow<Boolean> = context.dataStore.data.map { it[HIGH_PRECISION_KEY] ?: true }
    val offlineModeFlow: Flow<Boolean> = context.dataStore.data.map { it[OFFLINE_MODE_KEY] ?: false }
    val hapticFeedbackFlow: Flow<Boolean> = context.dataStore.data.map { it[HAPTIC_FEEDBACK_KEY] ?: false }
    val batteryOptimizationFlow: Flow<Boolean> = context.dataStore.data.map { it[BATTERY_OPT_KEY] ?: true }

    // 4. WRITE: Suspend functions to save data in the background
    suspend fun setHighPrecision(enabled: Boolean) {
        context.dataStore.edit { it[HIGH_PRECISION_KEY] = enabled }
    }

    suspend fun setOfflineMode(enabled: Boolean) {
        context.dataStore.edit { it[OFFLINE_MODE_KEY] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[HAPTIC_FEEDBACK_KEY] = enabled }
    }

    suspend fun setBatteryOptimization(enabled: Boolean) {
        context.dataStore.edit { it[BATTERY_OPT_KEY] = enabled }
    }
}