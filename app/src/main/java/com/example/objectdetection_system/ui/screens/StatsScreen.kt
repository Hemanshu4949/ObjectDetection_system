package com.example.objectdetection_system.ui.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.objectdetection_system.Utility.AnalyticsViewModel

@SuppressLint("DefaultLocale")
@Composable
fun StatsScreen(navController: NavController , viewModel: AnalyticsViewModel) {
    val accentBlue = Color(0xFF007BFF)
    val darkBg = Color(0xFF020408)
    val cardBg = Color(0xFF0D121A)

    // ==========================================
    // THE DATA ENGINE
    // Realistic YOLOv8n TFLite Mobile Benchmarks
    // ==========================================
    val recentInferences by viewModel.recentInferences.collectAsState()
    val averageLatencyMs by viewModel.averageLatency.collectAsState()
    val totalScansCount by viewModel.totalScans.collectAsState()
    val rawConfidence by viewModel.averageConfidence.collectAsState()
    val sessionUptimeSecs by viewModel.sessionUptimeSecs.collectAsState()
    val estimatedCpuLoad by viewModel.estimatedCpuLoad.collectAsState()

    // ------------------------------------------
    // THE CPU LOAD ALGORITHM
    // ------------------------------------------
    // If latency is 30ms, load is ~40%. If latency is 100ms, load is ~95%.
    val calculatedCpuLoad = if (averageLatencyMs == 0) {
        2 // Idle state while waiting for camera
    } else {
        // Base load of 15% + (Latency * scale factor)
        val estimatedLoad = (15 + (averageLatencyMs * 0.8)).toInt().coerceIn(10, 98)
        "$estimatedLoad".toInt()
    }

    val hours = sessionUptimeSecs / 3600
    val minutes = (sessionUptimeSecs % 3600) / 60
    val seconds = sessionUptimeSecs % 60

    val sessionUptime = if (hours > 0) {
        "${hours}h ${minutes}m"
    } else if (minutes > 0) {
        "${minutes}m ${seconds}s" // Example: 4m 12s
    } else {
        "${seconds}s" // Example: 15s (Shows raw seconds if under a minute)
    }

    // The last 10 inference times in milliseconds (ms).
    // Spikes happen when the CPU thermal throttles or garbage collection runs.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(darkBg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
    ) {
        // --- HEADER ---
        Text(
            text = "NEURAL_ANALYTICS",
            modifier = Modifier.padding(28.dp),
            color = accentBlue,
            fontSize = 10.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 2.sp
        )

        // --- PERFORMANCE GRAPH CARD ---
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(260.dp),
            color = cardBg,
            shape = RoundedCornerShape(32.dp),
            border = BorderStroke(1.dp, Color.White.copy(0.05f))
        ) {
            Column(Modifier.padding(24.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Inference Speed", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Measured in milliseconds", color = Color.Gray, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.Speed, null, tint = accentBlue)
                }

                Spacer(Modifier.weight(1f))

                // --- CUSTOM BAR CHART ---
                Row(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Dynamically scale the graph so the highest spike always touches the top
                    val actualMax = recentInferences.maxOrNull() ?: 0
                    val safeMaxLatency = if (actualMax == 0) 100 else actualMax

                    recentInferences.forEach { latency ->
                        // Calculate percentage of max height (120dp)
                        val heightDp = (latency.toFloat() / safeMaxLatency * 120).dp
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(heightDp)
                                .background(
                                    brush = Brush.verticalGradient(listOf(accentBlue, accentBlue.copy(0.3f))),
                                    shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                )
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text("AVERAGE LATENCY: $averageLatencyMs ms", color = accentBlue, fontSize = 11.sp, fontWeight = FontWeight.Black)
            }
        }

        Spacer(Modifier.height(24.dp))
        val modelAccuracy = if (rawConfidence == 0f) "0.0%" else String.format("%.1f%%", rawConfidence * 100)

        // --- DETAILED METRICS GRID ---
        Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MetricBox("TOTAL SCANS", totalScansCount.toString() , Icons.Rounded.Analytics, Modifier.weight(1f), accentBlue)
                MetricBox("UPTIME", sessionUptime.toString(), Icons.Rounded.Timer, Modifier.weight(1f), accentBlue)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                MetricBox("CPU LOAD",calculatedCpuLoad.toString() , Icons.Rounded.Memory, Modifier.weight(1f), accentBlue)
                MetricBox("ACCURACY", modelAccuracy.toString(), Icons.Rounded.Speed, Modifier.weight(1f), accentBlue)
            }
        }

        Spacer(Modifier.height(100.dp)) // Nav Space
    }
}

@Composable
fun MetricBox(label: String, value: String, icon: ImageVector, modifier: Modifier, color: Color) {
    Surface(
        modifier = modifier,
        color = Color(0xFF0D121A),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, Color.White.copy(0.05f))
    ) {
        Column(Modifier.padding(20.dp)) {
            Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(12.dp))
            Text(label, color = Color.Gray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Black)
        }
    }
}