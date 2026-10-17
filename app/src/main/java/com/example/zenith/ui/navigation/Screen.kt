package com.example.zenith.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector

// ─────────────────────────────────────────────────────────────────────────────
// Screen — sealed class defining every navigation destination in Zenith
//
// A sealed class is like an enum but each entry can carry its own data.
// Here every Screen has a route (string used by NavController to navigate),
// a label (shown in bottom nav), and an icon.
//
// Why sealed class over enum?
// Later when screens need arguments (e.g. Screen.SessionDetail(id = 5))
// sealed class handles that cleanly. Enum can't carry per-instance data.
// ─────────────────────────────────────────────────────────────────────────────

sealed class Screen(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    // The four bottom nav destinations
    data object Home : Screen(
        route = "home",
        label = "Home",
        icon  = Icons.Outlined.Home
    )

    data object Analytics : Screen(
        route = "analytics",
        label = "Analytics",
        icon  = Icons.Outlined.BarChart
    )

    data object Leaderboard : Screen(
        route = "leaderboard",
        label = "Ranks",
        icon  = Icons.Outlined.Leaderboard
    )

    data object Profile : Screen(
        route = "profile",
        label = "Profile",
        icon  = Icons.Outlined.Person
    )
}

// Not a bottom-nav tab: opened from Profile.
object HistoryRoute {
    const val ROUTE = "history"
}

// All bottom nav items in order — used to build the nav bar
val bottomNavScreens = listOf(
    Screen.Home,
    Screen.Analytics,
    Screen.Leaderboard,
    Screen.Profile
)