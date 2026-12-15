package com.example.objectdetection_system.Utility

import android.content.Context
import org.json.JSONObject

// 1. The Kotlin Blueprint for your JSON data
data class ProductData(
    val name: String,
    val calories: Int,
    val carbohydrates: String,
    val fat: String,
    val protein: String,
    val sugar: String,
    val sodium: String,
    val servingSize: String,
    val is_veg : String,
    val is_vegan : String,
    val is_glutan : String,
    val healthScore: String,
    val composition: Map<String, Float> , // Automatically converted to Floats for your Pie Chart!
    val allergens: List<String> // --- ADD THIS NEW FIELD ---
)

object ProductDatabase {

    // 2. The Search Engine
    fun getProductDetails(context: Context, rawId: String): ProductData? {
        // Read both files from the assets folder
        val productdata = loadJSONFromAsset(context, "product_data.json")

        // Search through both files
        return searchInJson(productdata, "products", rawId)
    }

    private fun searchInJson(jsonString: String?, arrayName: String, rawId: String): ProductData? {
        if (jsonString == null) return null

        try {
            val jsonObject = JSONObject(jsonString)
            val jsonArray = jsonObject.getJSONArray(arrayName)

            for (i in 0 until jsonArray.length()) {
                val item = jsonArray.getJSONObject(i)
                val name = item.getString("name")
                val safeRawId = rawId.lowercase().trim()
                // CRITICAL MATCHER: We convert "Balaji Mung Dal" to "balaji_mung_dal"
                // to match the exact ID coming from your YOLO AI!
                val formattedName = name.lowercase().replace(" ", "_")

                // We also check direct string inclusion just in case of typos (moong vs mung)
                if (formattedName == safeRawId || safeRawId.contains(formattedName) || formattedName.contains(safeRawId)) {

                    val nutrition = item.getJSONObject("nutrition")
                    val tags = item.getJSONObject("health_tags")
                    val rawComposition = item.getJSONObject("composition_percent_estimate")

                    // Convert composition {"potato": "45%"} to {"Potato": 45.0f} for the Pie Chart
                    val cleanComposition = mutableMapOf<String, Float>()
                    rawComposition.keys().forEach { key ->
                        val percentString = rawComposition.getString(key).replace("%", "")
                        val floatValue = percentString.toFloatOrNull() ?: 0f
                        val cleanKey = key.replace("_", " ").replaceFirstChar { it.uppercase() }
                        cleanComposition[cleanKey] = floatValue
                    }

                    // Handle JSON differences (snacks use 'sugars_g', drinks use 'sugar_g')
                    val sugarVal = if (nutrition.has("sugars_g")) nutrition.getInt("sugars_g") else nutrition.optInt("sugar_g", 0)

                    val allergensArray = item.optJSONArray("allergens")
                    val allergensList = mutableListOf<String>()
                    if (allergensArray != null) {
                        for (j in 0 until allergensArray.length()) {
                            allergensList.add(allergensArray.getString(j))
                        }
                    }

                    return ProductData(
                        name = name,
                        calories = nutrition.optInt("energy_kcal", 0),
                        carbohydrates = "${nutrition.optInt("carbohydrates_g", 0)}g",
                        fat = "${nutrition.optInt("fat_g", 0)}g",
                        protein = "${nutrition.optInt("protein_g", 0)}g",
                        sugar = "${sugarVal}g",
                        sodium = "${nutrition.optInt("sodium_mg", 0)}mg",
                        servingSize = item.getString("serving_size"),
                        is_veg = tags.optString("is_vegetarian" ,"unknown" ).uppercase(),
                        is_vegan = tags.optString("is_vegan" ,"unknown" ).uppercase(),
                        is_glutan = tags.optString("is_gluten_free" ,"unknown" ).uppercase(),
                        healthScore = tags.optString("processing_level", "unknown").uppercase(),
                        composition = cleanComposition ,
                        allergens = allergensList // 2. PASS IT TO THE DATA CLASS
                    )
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun loadJSONFromAsset(context: Context, fileName: String): String? {
        return try {
            context.assets.open(fileName).bufferedReader().use { it.readText() }
        } catch (ex: Exception) {
            ex.printStackTrace()
            null
        }
    }
}