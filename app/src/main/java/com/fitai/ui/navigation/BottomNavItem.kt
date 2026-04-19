// FILE: app/src/main/java/com/fitai/ui/navigation/BottomNavItem.kt
package com.fitai.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.ui.graphics.vector.ImageVector

sealed class BottomNavItem(
    val route: String,
    val icon: ImageVector,
    val label: String
) {
    object Dashboard : BottomNavItem(Screen.Dashboard.route, Icons.Default.Dashboard, "Home")
    object Fitness : BottomNavItem(Screen.Fitness.route, Icons.Default.FitnessCenter, "Fitness")
    object Diet : BottomNavItem(Screen.Diet.route, Icons.Default.Restaurant, "Diet")
    object Profile : BottomNavItem(Screen.Profile.route, Icons.Default.Person, "Profile")
}
