package com.example.objectdetection_system

import android.Manifest
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.objectdetection_system.Utility.AnalyticsViewModel
import com.example.objectdetection_system.ViewModel.AppSettingsViewModel
import com.example.objectdetection_system.ui.screens.AboutModelScreen
import com.example.objectdetection_system.ui.screens.DetectionScreen
import com.example.objectdetection_system.ui.screens.HomeScreen
import com.example.objectdetection_system.ui.screens.LogsScreen
import com.example.objectdetection_system.ui.screens.ProductDetailScreen
import com.example.objectdetection_system.ui.screens.SettingsScreen
import com.example.objectdetection_system.ui.screens.SplashScreen
import com.example.objectdetection_system.ui.screens.StatsScreen

@Composable
fun NavGraph(
    navController: NavHostController,
    hasCameraPermission: Boolean,
    cameraPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    sharedSettingsViewModel: AppSettingsViewModel,
    analyticsViewModel: AnalyticsViewModel ,
    modifier: Modifier = Modifier // ACCEPT THE PADDING MODIFIER HERE
) {

    NavHost(
        navController = navController,
        startDestination = "splash",
        modifier = modifier // APPLY IT TO THE NAVHOST HERE
    ) {
        composable("splash") {
            SplashScreen(navController)
        }

        composable("home") {
            HomeScreen(navController , analyticsViewModel)
        }

        composable("detection") {
            if (hasCameraPermission) {
                DetectionScreen(navController, sharedSettingsViewModel , analyticsViewModel)
            } else {
                SideEffect {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        }



        composable(
            route = "product_details/{productName}",
            arguments = listOf(navArgument("productName") { type = NavType.StringType })
        ) { backStackEntry ->
            // Extract the string from the route, providing a fallback just in case
            val rawName = backStackEntry.arguments?.getString("productName") ?: "UNKNOWN_PRODUCT"

            // Send it to the new screen
            ProductDetailScreen(navController, rawName , analyticsViewModel)
        }

        composable("about") {
            AboutModelScreen(navController)
        }

        composable("stats") { StatsScreen(navController , analyticsViewModel) }

        composable("logs") { LogsScreen(navController , analyticsViewModel) }

        composable("settings") { SettingsScreen(navController, sharedSettingsViewModel) }
    }
}