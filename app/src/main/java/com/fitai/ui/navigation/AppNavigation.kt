// FILE: app/src/main/java/com/fitai/ui/navigation/AppNavigation.kt
package com.fitai.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.NavHostController
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.fitai.ui.screen.auth.LoginScreen
import com.fitai.ui.screen.auth.RegisterScreen
import com.fitai.ui.screen.dashboard.DashboardScreen
import com.fitai.ui.screen.diet.DietPlanScreen
import com.fitai.ui.screen.diet.SavedPlansScreen
import com.fitai.ui.screen.fitness.FitnessScreen
import com.fitai.ui.screen.profile.ProfileScreen
import com.fitai.ui.screen.splash.SplashScreen

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
    object Dashboard : Screen("dashboard")
    object Fitness : Screen("fitness")
    object Diet : Screen("diet") {
        const val PREFILL_PROMPT_ARG = "prefillPrompt"
        const val ROUTE_WITH_ARGS = "diet?$PREFILL_PROMPT_ARG={$PREFILL_PROMPT_ARG}"

        fun createRoute(prefillPrompt: String): String {
            return "$route?$PREFILL_PROMPT_ARG=${android.net.Uri.encode(prefillPrompt)}"
        }
    }
    object SavedPlans : Screen("saved_plans")
    object Profile : Screen("profile")
}

@Composable
fun AppNavigation(
    navController: NavHostController,
    startDestination: String,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToDashboard = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }
        composable(Screen.Login.route) {
            LoginScreen(
                onNavigateToRegister = { navController.navigate(Screen.Register.route) },
                onLoginSuccess = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }
        composable(Screen.Register.route) {
            RegisterScreen(
                onNavigateToLogin = { navController.navigate(Screen.Login.route) },
                onRegisterSuccess = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onNavigateToDiet = { prefillPrompt ->
                    navController.navigate(Screen.Diet.createRoute(prefillPrompt))
                },
                onNavigateToSavedPlans = { navController.navigate(Screen.SavedPlans.route) }
            )
        }
        composable(Screen.Fitness.route) {
            FitnessScreen()
        }
        composable(
            route = Screen.Diet.ROUTE_WITH_ARGS,
            arguments = listOf(
                navArgument(Screen.Diet.PREFILL_PROMPT_ARG) {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            DietPlanScreen(
                onNavigateBack = { navController.popBackStack() },
                initialPrompt = backStackEntry.arguments
                    ?.getString(Screen.Diet.PREFILL_PROMPT_ARG)
                    .orEmpty()
            )
        }
        composable(Screen.SavedPlans.route) {
            SavedPlansScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(Screen.Profile.route) {
            ProfileScreen(
                onLogout = {
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
