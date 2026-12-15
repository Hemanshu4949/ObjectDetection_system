package com.example.objectdetection_system.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.objectdetection_system.Utility.AnalyticsViewModel
import com.example.objectdetection_system.Utility.ProductData
import com.example.objectdetection_system.Utility.ProductDatabase
import androidx.compose.runtime.collectAsState

@Composable
fun ProductDetailScreen(navController: NavController, rawProductName: String, analyticsViewModel: AnalyticsViewModel) {
    val context = LocalContext.current

    // UI Colors
    val bg = Color(0xFF060B14)
    val card = Color(0xFF101826)
    val blue = Color(0xFF2F80ED)
    val softBlue = Color(0xFF163A70)
    val white = Color.White

    // State to hold the parsed JSON data
    var productData by remember { mutableStateOf<ProductData?>(null) }

    // Fetch the data from the JSON vault when the screen loads!
    LaunchedEffect(rawProductName) {
        analyticsViewModel.incrementScans() // Log the scan for your stats dashboard!
        productData = ProductDatabase.getProductDetails(context, rawProductName)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
            .statusBarsPadding()
    ) {
        Text(
            "AI PRODUCT ANALYSIS",
            color = blue,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text("Ingredients Result", color = white, fontSize = 32.sp, fontWeight = FontWeight.Black)
        Text("Detailed smart analysis of detected packet", color = Color.Gray, fontSize = 15.sp)

        Spacer(modifier = Modifier.height(22.dp))

        // If the product was found in the JSON, show the data!
        productData?.let { product ->

            // --- HEADER CARD ---
            Card(
                colors = CardDefaults.cardColors(containerColor = card),
                shape = RoundedCornerShape(30.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF17345E),
                                        Color(0xFF0D1420)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "3D Model / Image goes here",
                            color = white.copy(alpha = 0.5f),
                            fontSize = 14.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        product.name,
                        color = white,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Confidence • ${
                            String.format(
                                "%.1f%%",
                                analyticsViewModel.averageConfidence.collectAsState().value * 100
                            )
                        }", color = Color.LightGray
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- QUICK STATS ---
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = card),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Energy", color = Color.LightGray, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                product.calories.toString(),
                                color = white,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("kcal", color = blue, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Color code the health score based on processing level!
                    val scoreColor =
                        when (product.healthScore) {
                            "LOW" -> Color(0xFF27AE60)
                            "MEDIUM" -> Color(
                                0xFFF2994A
                            )

                            else -> softBlue
                        }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = scoreColor),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text(
                                "Processing Level",
                                color = white.copy(alpha = 0.8f),
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                product.healthScore,
                                color = white,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Health Index", color = white.copy(alpha = 0.8f))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = card),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Is Vegetarian", color = Color.LightGray, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                product.is_veg,
                                color = white,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("", color = blue, fontWeight = FontWeight.Bold)
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = card),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Is vegan", color = Color.LightGray, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                product.is_vegan,
                                color = white,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = card),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("IS Glutan Free ", color = Color.LightGray, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                product.is_glutan,
                                color = white,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("kcal", color = blue, fontWeight = FontWeight.Bold)
                        }
                    }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = card),
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Text("Score", color = Color.LightGray, fontSize = 14.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                "6/10",
                                color = white,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("kcal", color = blue, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- DYNAMIC PIE CHART ---
            Card(
                colors = CardDefaults.cardColors(containerColor = card),
                shape = RoundedCornerShape(30.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "Ingredients Composition",
                        color = blue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    // Pass the dynamic map from the JSON directly to the chart!
                    Interactive3DPieChart(composition = product.composition)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- NUTRITION FACTS ---
            Card(
                colors = CardDefaults.cardColors(containerColor = card),
                shape = RoundedCornerShape(30.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        "Nutrition Facts",
                        color = blue,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    DetailRow("Carbohydrates", product.carbohydrates)
                    DetailRow("Sugar", product.sugar)
                    DetailRow("Protein", product.protein)
                    DetailRow("Total Fat", product.fat)
                    DetailRow("Sodium", product.sodium)
                    DetailRow("Serving Size", product.servingSize)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // --- ALLERGEN WARNINGS CARD ---
            if (product.allergens.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = card),
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text("Allergen Information", color = Color(0xFFEB5757), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(14.dp))

                        product.allergens.forEach { allergen ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Draw a small red warning dot
                                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(Color(0xFFEB5757)))
                                Spacer(modifier = Modifier.width(12.dp))

                                // Capitalize the first letter so it looks neat
                                val cleanAllergen = allergen.replaceFirstChar { it.uppercase() }
                                Text(cleanAllergen, color = Color.White, fontSize = 15.sp)
                            }
                            HorizontalDivider(color = Color(0x11FFFFFF))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp)) // Keep your existing Nav Bar padding

    } ?: run {
            // FALLBACK UI if the YOLO ID doesn't match the JSON!
            Box(
                modifier = Modifier.fillMaxSize().padding(top = 100.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Analyzing local database for: $rawProductName...", color = Color.Gray)
            }
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = Color.LightGray, fontSize = 15.sp)
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
    HorizontalDivider(color = Color(0x11FFFFFF)) // Extra subtle divider
}

// UPGRADED PIE CHART: Now accepts a dynamic Map instead of hardcoded floats!
@Composable
fun Interactive3DPieChart(composition: Map<String, Float>) {
    val labels = composition.keys.toList()
    val values = composition.values.toList()

    // Expanded color palette for products with many ingredients
    val colors = listOf(
        Color(0xFF2F80ED), Color(0xFF56CCF2), Color(0xFF1C3F6E),
        Color(0xFF8AB4F8), Color(0xFF9B51E0), Color(0xFFF2994A), Color(0xFFEB5757)
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.fillMaxWidth().height(260.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(220.dp)) {
                val total = values.sum().coerceAtLeast(1f)
                var startAngle = -90f
                val shadowStroke = 62f
                val mainStroke = 56f

                // Draw Shadows
                values.forEachIndexed { index, value ->
                    val sweep = 360f * (value / total)
                    drawArc(
                        color = colors[index % colors.size].copy(alpha = 0.35f),
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = shadowStroke),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 10f)
                    )
                    startAngle += sweep
                }

                // Draw Main Arcs
                startAngle = -90f
                values.forEachIndexed { index, value ->
                    val sweep = 360f * (value / total)
                    drawArc(
                        color = colors[index % colors.size],
                        startAngle = startAngle,
                        sweepAngle = sweep,
                        useCenter = false,
                        style = Stroke(width = mainStroke)
                    )
                    startAngle += sweep
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Ingredients", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${labels.size} items", color = Color.LightGray, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Draw the dynamic Legend
        labels.forEachIndexed { index, label ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(12.dp).clip(RoundedCornerShape(50)).background(colors[index % colors.size])
                )
                Spacer(modifier = Modifier.width(10.dp))
                // Formats "potato_flakes" -> "Potato Flakes"
                val cleanLabel = label.replace("_", " ").split(" ").joinToString(" ") { it.capitalize() }
                Text("$cleanLabel • ${values[index].toInt()}%", color = Color.White, fontSize = 14.sp)
            }
        }
    }
}