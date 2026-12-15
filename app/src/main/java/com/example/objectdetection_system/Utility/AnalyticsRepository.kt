package com.example.objectdetection_system.Utility

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.dataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

// Creates the single physical database file
val Context.dataStore_stats: DataStore<Preferences> by preferencesDataStore(name = "neural_blackbox")

class AnalyticsRepository(private val dataStore_stats: DataStore<Preferences>) {

    companion object {
        val TOTAL_SCANS = intPreferencesKey("total_scans")
        val ALL_TIME_UPTIME_SECS = longPreferencesKey("all_time_uptime")
        val AVG_CONFIDENCE = floatPreferencesKey("avg_confidence")
        val AVG_LATENCY = intPreferencesKey("avg_latency")
        val RECENT_INFERENCES = stringPreferencesKey("recent_inferences") // Stored as "32,45,38"

        val  TOTAL_SCAN_HISTORY = stringPreferencesKey("scan_history")
    }

    // --- READERS (Flows that instantly update when disk changes) ---
    val totalScansFlow: Flow<Int> = dataStore_stats.data.map { it[TOTAL_SCANS] ?: 0 }
    val allTimeUptimeFlow: Flow<Long> = dataStore_stats.data.map { it[ALL_TIME_UPTIME_SECS] ?: 0L }
    val avgConfidenceFlow: Flow<Float> = dataStore_stats.data.map { it[AVG_CONFIDENCE] ?: 0f }
    val avgLatencyFlow: Flow<Int> = dataStore_stats.data.map { it[AVG_LATENCY] ?: 0 }

    // --- READ THE HISTORY FROM THE DISK ---
    val scanHistoryFlow: Flow<List<AnalyticsViewModelFactory.ScanLog>> = dataStore_stats.data.map { prefs ->
        val rawJsonString = prefs[TOTAL_SCAN_HISTORY] ?: "[]" // Default to empty array

        val jsonArray = JSONArray(rawJsonString)
        val loadedList = mutableListOf<AnalyticsViewModelFactory.ScanLog>()

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            loadedList.add(
                AnalyticsViewModelFactory.ScanLog(
                    rawId = obj.getString("rawId"),
                    displayName = obj.getString("displayName"),
                    time = obj.getString("time"),
                    confidence = obj.getDouble("confidence").toFloat()
                )
            )
        }
        loadedList
    }


    val recentInferencesFlow: Flow<List<Int>> = dataStore_stats.data.map { prefs ->
        val rawString = prefs[RECENT_INFERENCES] ?: ""
        if (rawString.isEmpty()) {
            List(10) { 0 } // Default empty graph
        } else {
            rawString.split(",").mapNotNull { it.toIntOrNull() }
        }
    }

    // --- WRITERS (Asynchronous disk saves) ---
    suspend fun saveTotalScans(scans: Int) = dataStore_stats.edit { it[TOTAL_SCANS] = scans }
    suspend fun saveAllTimeUptime(secs: Long) = dataStore_stats.edit { it[ALL_TIME_UPTIME_SECS] = secs }
    suspend fun saveAvgConfidence(conf: Float) = dataStore_stats.edit { it[AVG_CONFIDENCE] = conf }
    suspend fun saveAvgLatency(latency: Int) = dataStore_stats.edit { it[AVG_LATENCY] = latency }

    suspend fun saveRecentInferences(list: List<Int>) {
        dataStore_stats.edit { prefs ->
            prefs[RECENT_INFERENCES] = list.joinToString(",")
        }
    }

    // --- WRITE THE HISTORY TO THE DISK ---
    suspend fun saveScanHistory(history: List<AnalyticsViewModelFactory.ScanLog>) {
        dataStore_stats.edit { prefs ->
            val jsonArray = JSONArray()

            history.forEach { log ->
                val obj = JSONObject()
                obj.put("rawId", log.rawId)
                obj.put("displayName", log.displayName)
                obj.put("time", log.time)
                obj.put("confidence", log.confidence)
                jsonArray.put(obj)
            }

            // Save the entire list as a single massive string!
            prefs[TOTAL_SCAN_HISTORY] = jsonArray.toString()
        }
    }
}