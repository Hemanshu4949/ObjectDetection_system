package com.example.objectdetection_system.Utility

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch


class AnalyticsViewModel(private val repository: AnalyticsRepository) : ViewModel() {



    // --- LIVE UI STATES ---
    private val _totalScans = MutableStateFlow(0)
    val totalScans = _totalScans.asStateFlow()

    private val _averageConfidence = MutableStateFlow(0f)
    val averageConfidence = _averageConfidence.asStateFlow()

    private val _averageLatency = MutableStateFlow(0)
    val averageLatency = _averageLatency.asStateFlow()

    private val _recentInferences = MutableStateFlow<List<Int>>(List(10) { 0 })
    val recentInferences = _recentInferences.asStateFlow()

    // Uptime variables
    private val _sessionUptimeSecs = MutableStateFlow(0L)
    val sessionUptimeSecs = _sessionUptimeSecs.asStateFlow()

    private var _allTimeUptimeSecs = 0L // Kept in memory, saved to disk on pause

    // --- SCAN HISTORY STATE ---
    private val _scanHistory = MutableStateFlow<List<AnalyticsViewModelFactory.ScanLog>>(emptyList())
    val scanHistory = _scanHistory.asStateFlow()

    // Extrapolated CPU Load
    private val _estimatedCpuLoad = MutableStateFlow("2%")
    val estimatedCpuLoad = _estimatedCpuLoad.asStateFlow()

    private var timerJob: Job? = null

    init {
        // BOOT SEQUENCE: Load everything from the hard drive into RAM
        viewModelScope.launch { repository.totalScansFlow.collect { _totalScans.value = it } }
        viewModelScope.launch { repository.avgConfidenceFlow.collect { _averageConfidence.value = it } }
        viewModelScope.launch { repository.avgLatencyFlow.collect { _averageLatency.value = it } }
        viewModelScope.launch { repository.recentInferencesFlow.collect { _recentInferences.value = it } }
        viewModelScope.launch { repository.allTimeUptimeFlow.collect { _allTimeUptimeSecs = it } }
        // 1. BOOT SEQUENCE: Load the saved history into RAM!
        viewModelScope.launch {
            repository.scanHistoryFlow.collect { savedHistory ->
                _scanHistory.value = savedHistory
            }
        }

    }



    // Call this exactly when the Model returns a successful product match
    fun logSuccessfulScan(rawId: String, confidence: Float?) {
        val displayName = rawId.replace("_", " ").split(" ").joinToString(" ") {
            it.replaceFirstChar { char -> char.uppercase() }
        }
        val currentTime = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(java.util.Date())

        val newLog = AnalyticsViewModelFactory.ScanLog(rawId, displayName, currentTime,
            confidence?.toFloat() ?: 0f
        )

        // Keep the newest 50 scans
        val updatedList = listOf(newLog) + _scanHistory.value.take(49)
        _scanHistory.value = updatedList

        // 3. THE MISSING PIECE: Fire and forget to the hard drive!
        viewModelScope.launch {
            repository.saveScanHistory(updatedList)
        }
    }

    // --- 1. UPTIME TRACKER (Tied to OS Hardware) ---
    fun startUptimeTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                _sessionUptimeSecs.value += 1
                _allTimeUptimeSecs += 1
            }
        }
    }

    fun pauseUptimeTimer() {
        timerJob?.cancel()
        timerJob = null

        // Save the All-Time uptime to disk ONLY when pausing to save battery
        viewModelScope.launch { repository.saveAllTimeUptime(_allTimeUptimeSecs) }
    }

    // --- 2. METRICS PROCESSOR ---
    fun incrementScans() {
        _totalScans.value += 1
        viewModelScope.launch { repository.saveTotalScans(_totalScans.value) }
    }

    fun logInference(latencyMs: Int, confidence: Float) {
        // 1. Update Graph Data
        val currentList = _recentInferences.value.toMutableList()
        if (currentList.size >= 10) currentList.removeAt(0)
        currentList.add(latencyMs)

        _recentInferences.value = currentList
        viewModelScope.launch { repository.saveRecentInferences(currentList) }

        // 2. Update Latency & CPU Load
        if (currentList.isNotEmpty()) {
            val newAvgLatency = currentList.average().toInt()
            _averageLatency.value = newAvgLatency
            viewModelScope.launch { repository.saveAvgLatency(newAvgLatency) }

            // CPU Math: 15% base + (latency * 0.8), capped between 10% and 98%
            val cpuMath = (15 + (newAvgLatency * 0.8)).toInt().coerceIn(10, 98)
            _estimatedCpuLoad.value = "$cpuMath%"
        }

        // 3. Update Confidence (Exponential Moving Average)
        val currentConf = _averageConfidence.value
        val newConf = if (currentConf == 0f) confidence else (currentConf * 0.9f) + (confidence * 0.1f)

        _averageConfidence.value = newConf
        viewModelScope.launch { repository.saveAvgConfidence(newConf) }
    }
}

// Factory required to pass the Repository into the ViewModel
class AnalyticsViewModelFactory(private val repository: AnalyticsRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AnalyticsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AnalyticsViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }


    // The data structure for a single scan event
    data class ScanLog(
        val rawId: String,       // e.g., "balaji_mung_dal" (Used for navigation)
        val displayName: String, // e.g., "Balaji Mung Dal" (Used for UI)
        val time: String,        // e.g., "12:45 PM"
        val confidence: Float    // e.g., 0.98f
    )
}