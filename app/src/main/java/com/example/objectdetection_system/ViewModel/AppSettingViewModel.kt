package com.example.objectdetection_system.ViewModel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.objectdetection_system.Utility.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppSettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    // --- 1. THE READ PIPELINE ---
    // stateIn automatically reads the flow and caches the latest value for Compose!
    val isHighPrecision: StateFlow<Boolean> = repository.highPrecisionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    // We invert the Offline data from the database into Online data for the UI
    val isOnlineMode: StateFlow<Boolean> = repository.offlineModeFlow
        .map { isOffline -> !isOffline }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true) // Default is Online

    val isHapticEnabled: StateFlow<Boolean> = repository.hapticFeedbackFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isBatteryOptEnabled: StateFlow<Boolean> = repository.batteryOptimizationFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    // --- 2. THE WRITE PIPELINE ---
    // Because DataStore edits are async, we launch them in the viewModelScope
    fun setHighPrecision(enabled: Boolean) {
        viewModelScope.launch { repository.setHighPrecision(enabled) }
    }

    fun setOnlineMode(isOnline: Boolean) {
        viewModelScope.launch { repository.setOfflineMode(!isOnline) } // Invert back for storage
    }

    fun setHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticFeedback(enabled) }
    }

    fun setBatteryOptimization(enabled: Boolean) {
        viewModelScope.launch { repository.setBatteryOptimization(enabled) }
    }

    // 1. The private, changeable state. (Only the ViewModel can change this)
    // We default to false (Offline mode)
    private val _isOnlineMode = MutableStateFlow(false)

    // --- 2. HIGH PRECISION MODE ---
    private val _isHighPrecision = MutableStateFlow(true) // Defaulting to true based on your original UI

    // --- 3. HAPTIC FEEDBACK ---
    private val _isHapticEnabled = MutableStateFlow(false)

    // --- 4. BATTERY OPTIMIZATION ---
    private val _isBatteryOptEnabled = MutableStateFlow(true)

}