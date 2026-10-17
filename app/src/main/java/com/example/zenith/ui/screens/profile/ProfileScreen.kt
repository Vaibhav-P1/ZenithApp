package com.example.zenith.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.res.stringResource
import com.example.zenith.R
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AuthState
import com.example.zenith.viewmodel.AuthViewModel
import com.example.zenith.viewmodel.ProfileViewModel

// ─────────────────────────────────────────────────────────────────────────────
// ProfileScreen — Modern productivity profile & user statistics dashboard
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    onNavigateToAchievements: () -> Unit = {},
    onNavigateToHistory: () -> Unit = {}
) {
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val user = (authState as? AuthState.LoggedIn)?.user

    // Signing out while a session is running: stop and save it first, never carry it over.
    val signOutPrompt by authViewModel.signOutPrompt.collectAsStateWithLifecycle()
    val signOutFailed by authViewModel.signOutFailed.collectAsStateWithLifecycle()
    if (signOutPrompt) {
        AlertDialog(
            onDismissRequest = authViewModel::dismissSignOutPrompt,
            title = { Text(stringResource(R.string.sign_out_running_title)) },
            text = { Text(stringResource(R.string.sign_out_running_message)) },
            confirmButton = {
                TextButton(onClick = authViewModel::confirmStopAndSignOut) {
                    Text(stringResource(R.string.sign_out_stop_and_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = authViewModel::dismissSignOutPrompt) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    if (signOutFailed) {
        AlertDialog(
            onDismissRequest = authViewModel::dismissSignOutFailed,
            title = { Text(stringResource(R.string.sign_out_failed_title)) },
            text = { Text(stringResource(R.string.sign_out_failed_message)) },
            confirmButton = {
                TextButton(onClick = authViewModel::dismissSignOutFailed) {
                    Text(stringResource(R.string.notice_ok))
                }
            }
        )
    }

    val totalSeconds            by viewModel.totalSeconds.collectAsStateWithLifecycle()
    val todaySeconds            by viewModel.todaySeconds.collectAsStateWithLifecycle()
    val weekSeconds             by viewModel.weekSeconds.collectAsStateWithLifecycle()
    val monthSeconds            by viewModel.monthSeconds.collectAsStateWithLifecycle()

    val currentStreak           by viewModel.currentStreak.collectAsStateWithLifecycle()
    val longestStreak           by viewModel.longestStreak.collectAsStateWithLifecycle()
    val topCategories           by viewModel.topCategories.collectAsStateWithLifecycle()

    val todayCategoryBreakdown  by viewModel.todayCategoryBreakdown.collectAsStateWithLifecycle()
    val weekCategoryBreakdown   by viewModel.weekCategoryBreakdown.collectAsStateWithLifecycle()
    val monthCategoryBreakdown  by viewModel.monthCategoryBreakdown.collectAsStateWithLifecycle()

    val totalSessions           by viewModel.totalSessions.collectAsStateWithLifecycle()

    val scholarRank = getScholarRank(totalSeconds)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

        // ── User Avatar & Identity Card ─────────────────────────────────
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithSurfaceVar)
                .border(2.dp, ZenithBorderMid, RoundedCornerShape(50.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text       = user?.displayName?.firstOrNull()?.toString()?.uppercase() ?: "Z",
                fontSize   = 32.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text       = user?.displayName ?: "Zenith Student",
            fontSize   = 22.sp,
            fontWeight = FontWeight.Light,
            color      = ZenithPlatinum
        )

        if (!user?.email.isNullOrBlank()) {
            Text(
                text     = user?.email ?: "",
                fontSize = 13.sp,
                color    = ZenithMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Scholar Rank Pill Badge ─────────────────────────────────────
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithAmber.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Text(
                text          = scholarRank.uppercase(),
                fontSize      = 11.sp,
                fontWeight    = FontWeight.Medium,
                color         = ZenithAmber,
                letterSpacing = 1.sp
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── 2x2 Core Productivity Stats Grid ──────────────────────────────
        SectionLabel("Core Focus Stats")
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileStatCard(
                label    = "Total Focus Time",
                value    = formatHoursAndMinutes(totalSeconds),
                icon     = androidx.compose.material.icons.Icons.Rounded.Schedule,
                modifier = Modifier.weight(1f)
            )
            ProfileStatCard(
                label    = "Current Streak",
                value    = "$currentStreak Days",
                icon     = androidx.compose.material.icons.Icons.Rounded.LocalFireDepartment,
                modifier = Modifier.weight(1f),
                color    = ZenithAmber
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileStatCard(
                label    = "Best Streak",
                value    = "$longestStreak Days",
                icon     = androidx.compose.material.icons.Icons.Rounded.EmojiEvents,
                modifier = Modifier.weight(1f),
                color    = ZenithAmber
            )
            ProfileStatCard(
                label    = "Sessions",
                value    = "$totalSessions",
                icon     = androidx.compose.material.icons.Icons.Rounded.Timer,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Top Subjects Breakdown ───────────────────────────────────────
        if (topCategories.isNotEmpty()) {
            SectionLabel("Top Subjects Studied")
            Spacer(modifier = Modifier.height(12.dp))

            val maxCategorySeconds = topCategories.firstOrNull()?.total ?: 1

            topCategories.take(5).forEach { category ->
                TopCategoryRow(
                    category     = category,
                    maxSeconds   = maxCategorySeconds
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Session history (edit / delete / notes) ──────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
                .clickable { onNavigateToHistory() }
                .padding(vertical = 14.dp)
        ) {
            Text(
                text       = androidx.compose.ui.res.stringResource(com.example.zenith.R.string.history_open),
                fontSize   = 14.sp,
                color      = ZenithPlatinum,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── Daily goal ───────────────────────────────────────────────────
        val goalMinutes by viewModel.goalMinutes.collectAsStateWithLifecycle()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderMid, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text     = stringResource(R.string.goal_setting_title),
                fontSize = 14.sp,
                color    = ZenithPlatinum
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(
                    onClick = { viewModel.changeGoal(-com.example.zenith.domain.goals.DailyGoalLimits.STEP_MINUTES) },
                    enabled = goalMinutes > com.example.zenith.domain.goals.DailyGoalLimits.MIN_MINUTES
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.goal_setting_decrease),
                        tint = ZenithPlatinum
                    )
                }
                Text(
                    text       = stringResource(R.string.goal_setting_value, goalMinutes),
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color      = ZenithAmber
                )
                androidx.compose.material3.IconButton(
                    onClick = { viewModel.changeGoal(com.example.zenith.domain.goals.DailyGoalLimits.STEP_MINUTES) },
                    enabled = goalMinutes < com.example.zenith.domain.goals.DailyGoalLimits.MAX_MINUTES
                ) {
                    androidx.compose.material3.Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.goal_setting_increase),
                        tint = ZenithPlatinum
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Shareable Progress Card ──────────────────────────────────────
        SectionLabel("Shareable Progress Card")
        Spacer(modifier = Modifier.height(12.dp))

        ShareCardPreview(
            totalSeconds           = totalSeconds,
            todaySeconds           = todaySeconds,
            weekSeconds            = weekSeconds,
            monthSeconds           = monthSeconds,
            currentStreak          = currentStreak,
            todayBreakdown         = todayCategoryBreakdown,
            weekBreakdown          = weekCategoryBreakdown,
            monthBreakdown         = monthCategoryBreakdown,
            userName               = user?.displayName ?: "Zenith Student"
        )

        Spacer(modifier = Modifier.height(28.dp))

        // ── Account & Sign Out Action ────────────────────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .border(1.dp, ZenithRose.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
                .clickable { authViewModel.onSignOutClicked() }
                .padding(vertical = 14.dp)
        ) {
            Text(
                text       = "Sign out of Zenith",
                fontSize   = 14.sp,
                color      = ZenithRose,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENTS & HELPERS
// ─────────────────────────────────────────────────────────────────────────────

private fun getScholarRank(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    return when {
        hours < 10  -> "Novice Scholar"
        hours < 50  -> "Focused Scholar"
        hours < 100 -> "Deep Work Master"
        else        -> "Zenith Legend"
    }
}

private fun formatHoursAndMinutes(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else  -> "0m"
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text          = text,
        fontSize      = 11.sp,
        color         = ZenithMuted,
        letterSpacing = 0.8.sp,
        modifier      = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ProfileStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = ZenithPlatinum
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Column {
            Text(
                text          = label,
                fontSize      = 11.sp,
                color         = ZenithMuted,
                letterSpacing = 0.6.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        imageVector        = icon,
                        contentDescription = null,
                        tint               = color,
                        modifier           = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text       = value,
                    fontSize   = 18.sp,
                    fontWeight = FontWeight.Light,
                    color      = color
                )
            }
        }
    }
}

@Composable
private fun TopCategoryRow(
    category: CategoryTotal,
    maxSeconds: Int
) {
    val fraction = if (maxSeconds > 0) category.total.toFloat() / maxSeconds else 0f
    val hours    = category.total / 3600
    val minutes  = (category.total % 3600) / 60
    val formattedTime = if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Text(
                    text       = category.category,
                    fontSize   = 14.sp,
                    color      = ZenithPlatinum,
                    fontWeight = FontWeight.Normal
                )
                Text(
                    text     = formattedTime,
                    fontSize = 13.sp,
                    color    = ZenithSilver
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ZenithBorderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ZenithPlatinum.copy(alpha = 0.7f))
                )
            }
        }
    }
}