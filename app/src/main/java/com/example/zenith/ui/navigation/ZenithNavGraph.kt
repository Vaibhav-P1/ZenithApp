package com.example.zenith.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.zenith.ui.screens.analytics.AnalyticsScreen
import com.example.zenith.ui.screens.home.HomeScreen
import com.example.zenith.ui.screens.leaderboard.LeaderboardScreen
import com.example.zenith.ui.screens.profile.ProfileScreen

// ─────────────────────────────────────────────────────────────────────────────
// ZenithNavGraph — maps route strings to actual screen composables
//
// NavHost is the container that swaps screens in and out.
// Each composable { } block registers one route.
// When NavController.navigate("analytics") is called, NavHost
// finds the matching composable block and renders it.
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ZenithNavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController    = navController,
        startDestination = Screen.Home.route,   // first screen shown
        modifier         = modifier
    ) {
        composable(route = Screen.Home.route) {
            HomeScreen()
        }

        composable(route = Screen.Analytics.route) {
            AnalyticsScreen()
        }

        composable(route = Screen.Leaderboard.route) {
            LeaderboardScreen()
        }

        composable(route = Screen.Profile.route) {
            ProfileScreen()
        }
    }
}