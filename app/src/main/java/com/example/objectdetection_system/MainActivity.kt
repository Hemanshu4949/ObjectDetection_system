package com.example.objectdetection_system

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.example.objectdetection_system.Utility.AnalyticsRepository
import com.example.objectdetection_system.Utility.AnalyticsViewModel
import com.example.objectdetection_system.Utility.AnalyticsViewModelFactory
import com.example.objectdetection_system.Utility.SettingsRepository
import com.example.objectdetection_system.Utility.dataStore
import com.example.objectdetection_system.ViewModel.AppSettingsViewModel
import com.example.objectdetection_system.ui.MainScreen

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settingsRepository = SettingsRepository(applicationContext)

        val repository = AnalyticsRepository(applicationContext.dataStore)


        val viewModelFactory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                @Suppress("UNCHECKED_CAST")
                return AppSettingsViewModel(settingsRepository) as T
            }
        }

        setContent {
            val context = LocalContext.current
            val analyticsViewModel: AnalyticsViewModel = viewModel(factory = AnalyticsViewModelFactory(
                repository
            )
            )

            val sharedSettingsViewModel: AppSettingsViewModel = viewModel(factory = viewModelFactory)
            // 1. Track permission state
            var hasCameraPermission by remember {
                mutableStateOf(
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                )
            }

            // 2. Define the launcher to ask for permission
            val launcher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { isGranted ->
                    hasCameraPermission = isGranted
                }
            )

            // 3. Ask for permission as soon as the app opens
            LaunchedEffect(Unit) {
                if (!hasCameraPermission) {
                    launcher.launch(Manifest.permission.CAMERA)
                }
            }

            // 4. Pass EVERYTHING to the NavGraph
            MainScreen(
                hasCameraPermission = hasCameraPermission,
                cameraPermissionLauncher = launcher,
                sharedSettingsViewModel = sharedSettingsViewModel ,
                analyticsViewModel = analyticsViewModel
            )
        }
    }
}