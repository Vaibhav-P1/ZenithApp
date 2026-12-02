package com.example.zenith.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.screens.achievements.AchievementsScreen
import com.example.zenith.ui.screens.analytics.AnalyticsScreen
import com.example.zenith.ui.screens.history.HistoryScreen
import com.example.zenith.ui.screens.home.HomeScreen
import com.example.zenith.ui.screens.leaderboard.LeaderboardScreen
import com.example.zenith.ui.screens.profile.ProfileScreen
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy

@Composable
fun ZenithNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    onEnterFocusMode: (seconds: Int, state: TimerState) -> Unit  // ← new
) {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    NavHost(
        navController      = navController,
        startDestination   = Screen.Home.route,
        modifier           = modifier,
        enterTransition    = { NavMotion.enter(this, reduced) },
        exitTransition     = { NavMotion.exit(this, reduced) },
        popEnterTransition = { NavMotion.enter(this, reduced) },
        popExitTransition  = { NavMotion.exit(this, reduced) }
    ) {
        composable(route = Screen.Home.route) {
            HomeScreen(onEnterFocusMode = onEnterFocusMode)
        }
        composable(route = Screen.Analytics.route) {
            AnalyticsScreen()
        }
        composable(route = Screen.Leaderboard.route) {
            LeaderboardScreen()
        }
        composable(route = Screen.Profile.route) {
            ProfileScreen(
                onNavigateToHistory = { navController.navigate(HistoryRoute.ROUTE) },
                onNavigateToAchievements = { navController.navigate(AchievementsRoute.ROUTE) }
            )
        }
        composable(route = AchievementsRoute.ROUTE) {
            AchievementsScreen(onBack = { navController.popBackStack() })
        }
        composable(route = HistoryRoute.ROUTE) {
            HistoryScreen(onBack = { navController.popBackStack() })
        }
    }
}