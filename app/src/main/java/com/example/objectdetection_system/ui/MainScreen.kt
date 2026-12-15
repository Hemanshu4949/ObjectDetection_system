package com.example.objectdetection_system.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.objectdetection_system.NavGraph
import com.example.objectdetection_system.Utility.AnalyticsViewModel
import com.example.objectdetection_system.ViewModel.AppSettingsViewModel
import com.example.objectdetection_system.ui.screens.NavIconDetailed

// --- THE NAVIGATION ITEMS ---
sealed class BottomNavItem(val route: String, val title: String, val icon: ImageVector) {
    object Home : BottomNavItem("home", "Home", Icons.Rounded.Home)
    object Detection : BottomNavItem("detection", "Scan", Icons.Rounded.CameraAlt)
    object Stats : BottomNavItem("stats", "Stats", Icons.Rounded.Analytics)
    object Settings : BottomNavItem("settings", "Settings", Icons.Rounded.Settings)
}

// --- THE UI SHELL ---
@Composable
fun MainScreen(
    hasCameraPermission: Boolean,
    cameraPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
    sharedSettingsViewModel: AppSettingsViewModel ,
    analyticsViewModel: AnalyticsViewModel
) {
    val navController = rememberNavController()

    // Read the current screen to know when to hide/show the bottom bar
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // The routes where the bottom bar should be visible
    val bottomBarRoutes = listOf("home", "logs", "stats", "settings")

    // --- THE GLOBAL BACK BUTTON OVERRIDE ---
    // This activates ONLY if the user is NOT on the "home" or "splash" screens.
    BackHandler(enabled = currentRoute != "home" && currentRoute != "splash") {
        navController.navigate("home") {
            // 1. '0' targets the absolute root of the app.
            // Setting inclusive = true wipes every single screen out of the device's memory.
            popUpTo(0) {
                inclusive = true
            }
            // 2. Ensures we don't accidentally create two "home" screens on top of each other.
            launchSingleTop = true
        }
    }

    Scaffold(
        bottomBar = {
            // 1. Check if we should draw the bar on this screen
            if (currentRoute in bottomBarRoutes) {
                FloatingProNav(navController = navController, currentRoute = currentRoute ?: "home")
            }
        },
        containerColor = Color(0xFF020408) // Match your dark theme background
    ) { innerPadding ->
        // THE FIX: innerPadding perfectly calculates the height of the BottomNavigationBar.
        // By applying it here, every screen inside the NavGraph stops exactly above the bar!
        NavGraph(
            navController = navController,
            hasCameraPermission = hasCameraPermission,
            cameraPermissionLauncher = cameraPermissionLauncher,
            sharedSettingsViewModel = sharedSettingsViewModel,
            analyticsViewModel = analyticsViewModel ,
            modifier = Modifier.padding(innerPadding)
        )
    }
}

// --- THE BOTTOM BAR COMPONENT ---
@Composable
fun BottomNavigationBar(navController: NavHostController, currentRoute: String?) {
    val items = listOf(
        BottomNavItem.Home,
        BottomNavItem.Detection,
        BottomNavItem.Stats,
        BottomNavItem.Settings
    )

//    NavigationBar(
//        containerColor = Color(0xFF020408),
//        contentColor = Color.White
//    ) {
//        items.forEach { item ->
//            NavigationBarItem(
//                icon = { Icon(item.icon, contentDescription = item.title) },
//                label = { Text(text = item.title) },
//                selected = currentRoute == item.route,
//                colors = NavigationBarItemDefaults.colors(
//                    selectedIconColor = Color(0xFF007BFF), // Accent Blue
//                    unselectedIconColor = Color.Gray,
//                    selectedTextColor = Color(0xFF007BFF),
//                    unselectedTextColor = Color.Gray,
//                    indicatorColor = Color.Transparent
//                ),
//                onClick = {
//                    if (currentRoute != item.route) {
//                        navController.navigate(item.route) {
//                            // Pop up to the start destination of the graph to
//                            // avoid building up a large stack of destinations
//                            navController.graph.startDestinationRoute?.let { route ->
//                                popUpTo(route) { saveState = true }
//                            }
//                            // Avoid multiple copies of the same destination
//                            launchSingleTop = true
//                            // Restore state when reselecting a previously selected item
//                            restoreState = true
//                        }
//                    }
//                }
//            )
//        }
//    }
}
@Composable
fun FloatingProNav(navController: NavController, currentRoute: String) {
    Surface(
        modifier = Modifier.padding(24.dp).height(68.dp).fillMaxWidth(),
        color = Color(0xFF161B22).copy(0.95f),
        shape = CircleShape,
        border = BorderStroke(1.dp, Color.White.copy(0.1f))
    ) {
        Row(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            NavIconDetailed(Icons.Rounded.Home, "Home", currentRoute == "home") {
                if (currentRoute != "home") navController.navigate("home") { popUpTo("home")
                    launchSingleTop = true }
            }
            NavIconDetailed(Icons.Rounded.BarChart, "Stats", currentRoute == "stats") {
                if (currentRoute != "stats") navController.navigate("stats") { popUpTo("home")
                    launchSingleTop = true}
            }
            NavIconDetailed(Icons.Rounded.History, "Logs", currentRoute == "logs") {
                if (currentRoute != "logs") navController.navigate("logs"){ popUpTo("home")
                    launchSingleTop = true}
            }
            NavIconDetailed(Icons.Rounded.Settings, "Set", currentRoute == "settings") {
                if (currentRoute != "settings") navController.navigate("settings"){ popUpTo("home")
                    launchSingleTop = true
                }
            }
        }
    }
}
