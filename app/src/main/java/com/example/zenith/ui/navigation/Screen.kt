package com.example.zenith.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.zenith.R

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
    @StringRes val labelRes: Int,
    @StringRes val railLabelRes: Int,
    val icon: ImageVector
) {
    // The four bottom nav destinations
    data object Home : Screen(
        route = "home",
        labelRes = R.string.nav_home,
        railLabelRes = R.string.nav_home,
        icon  = Icons.Outlined.Home
    )

    data object Analytics : Screen(
        route = "analytics",
        labelRes = R.string.nav_analytics,
        railLabelRes = R.string.nav_stats,
        icon  = Icons.Outlined.BarChart
    )

    data object Leaderboard : Screen(
        route = "leaderboard",
        labelRes = R.string.nav_ranks,
        railLabelRes = R.string.nav_ranks,
        icon  = Icons.Outlined.Leaderboard
    )

    data object Profile : Screen(
        route = "profile",
        labelRes = R.string.nav_profile,
        railLabelRes = R.string.nav_profile,
        icon  = Icons.Outlined.Person
    )
}

// Not a bottom-nav tab: opened from Profile.
object HistoryRoute {
    const val ROUTE = "history"
}

object AchievementsRoute {
    const val ROUTE = "achievements"
}

// History and Achievements are opened from Profile, so the Profile tab stays selected.
fun navSelection(route: String?): String? =
    if (route == HistoryRoute.ROUTE || route == AchievementsRoute.ROUTE) Screen.Profile.route else route

// All bottom nav items in order — used to build the nav bar
val bottomNavScreens = listOf(
    Screen.Home,
    Screen.Analytics,
    Screen.Leaderboard,
    Screen.Profile
)