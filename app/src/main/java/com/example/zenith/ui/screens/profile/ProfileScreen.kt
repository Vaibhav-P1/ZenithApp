package com.example.zenith.ui.screens.profile

import com.example.zenith.domain.onboarding.TourTarget
import com.example.zenith.ui.components.tour.LocalTour
import com.example.zenith.ui.components.tour.tourTarget
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.CircularProgressIndicator
import com.example.zenith.viewmodel.AccountDeletionViewModel
import com.example.zenith.viewmodel.DeletionOutcome
import com.example.zenith.viewmodel.DeletionUi
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.domain.achievements.AchievementLevel
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.domain.profile.Monogram
import com.example.zenith.domain.stats.StripDay
import com.example.zenith.ui.components.MonogramAvatar
import com.example.zenith.ui.components.ZenithSheet
import com.example.zenith.ui.screens.achievements.levelNameRes
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.formatDuration
import com.example.zenith.viewmodel.AuthState
import com.example.zenith.viewmodel.AuthViewModel
import com.example.zenith.viewmodel.ProfileViewModel

// ─────────────────────────────────────────────────────────────────────────────
// ProfileScreen — who you are (monogram avatar and level), one total-focus card, two streak
// cards, and grouped lists of actions.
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
    val context = androidx.compose.ui.platform.LocalContext.current
    val deletion: AccountDeletionViewModel = hiltViewModel()
    val deletionState by deletion.state.collectAsStateWithLifecycle()

    // Signing out while a session is running: stop and save it first, never carry it over.
    val signOutPrompt by authViewModel.signOutPrompt.collectAsStateWithLifecycle()
    val signOutFailed by authViewModel.signOutFailed.collectAsStateWithLifecycle()
    if (signOutPrompt) {
        AlertDialog(
            onDismissRequest = authViewModel::dismissSignOutPrompt,
            containerColor = ZenithSurface,
            title = { Text(stringResource(R.string.sign_out_running_title)) },
            text = { Text(stringResource(R.string.sign_out_running_message)) },
            confirmButton = {
                TextButton(onClick = authViewModel::confirmStopAndSignOut) {
                    Text(stringResource(R.string.sign_out_stop_and_sign_out), color = ZenithRose)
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
            containerColor = ZenithSurface,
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
    val todayCategoryBreakdown  by viewModel.todayCategoryBreakdown.collectAsStateWithLifecycle()
    val weekCategoryBreakdown   by viewModel.weekCategoryBreakdown.collectAsStateWithLifecycle()
    val monthCategoryBreakdown  by viewModel.monthCategoryBreakdown.collectAsStateWithLifecycle()
    val totalSessions           by viewModel.totalSessions.collectAsStateWithLifecycle()
    val goalMinutes             by viewModel.goalMinutes.collectAsStateWithLifecycle()
    val unlocked                by viewModel.achievementsUnlocked.collectAsStateWithLifecycle()
    val achievementsTotal       by viewModel.achievementsTotal.collectAsStateWithLifecycle()
    val lastSevenDays           by viewModel.lastSevenDays.collectAsStateWithLifecycle()

    var showShareCard by remember { mutableStateOf(false) }
    val displayName = user?.displayName ?: stringResource(R.string.profile_default_name)
    val level = AchievementLevel.of(unlocked)

    Box(modifier = Modifier.fillMaxSize().background(ZenithBlack), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZenithSpacing.gutter)
                .padding(top = 24.dp, bottom = 120.dp),   // bottom clears the floating nav
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ── Identity ────────────────────────────────────────────────
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                MonogramAvatar(
                    letters = Monogram.of(user?.displayName),
                    level = level.level,
                    progress = AchievementLevel.progressToNext(unlocked),
                    description = stringResource(R.string.profile_avatar_a11y, displayName, level.level)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = ZenithPlatinum,
                        maxLines = 2
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(ShapeSmall)
                            .clickable(role = Role.Button, onClick = onNavigateToAchievements)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(levelNameRes(level.level)).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = ZenithAmber
                            )
                            Text(
                                text = "· " + stringResource(R.string.profile_level_of, level.level, AchievementLevel.COUNT),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZenithMuted
                            )
                        }
                        val nextAt = level.nextAt
                        Text(
                            text = if (nextAt == null) stringResource(R.string.achievements_level_max)
                            else {
                                val more = level.moreToNext(unlocked)
                                pluralStringResource(R.plurals.achievements_level_hint, more, more, stringResource(levelNameRes(level.level + 1)))
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = ZenithSilver
                        )
                    }
                }
            }

            // ── Total focus ─────────────────────────────────────────────
            TotalFocusCard(
                totalSeconds = totalSeconds,
                sessions = totalSessions,
                lastSevenDays = lastSevenDays,
                modifier = Modifier.padding(top = 6.dp)
            )

            // ── Streaks ─────────────────────────────────────────────────
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StreakCard(
                    icon = Icons.Rounded.LocalFireDepartment,
                    value = pluralStringResource(R.plurals.home_streak_days, currentStreak, currentStreak),
                    label = stringResource(R.string.profile_current_streak),
                    accent = true,
                    modifier = Modifier.weight(1f)
                )
                StreakCard(
                    icon = Icons.Rounded.EmojiEvents,
                    value = pluralStringResource(R.plurals.home_streak_days, longestStreak, longestStreak),
                    label = stringResource(R.string.profile_best_streak),
                    accent = false,
                    modifier = Modifier.weight(1f)
                )
            }

            // ── Lists ───────────────────────────────────────────────────
            GroupLabel(stringResource(R.string.profile_group_progress))
            ListCard {
                NavRow(
                    icon = Icons.Rounded.EmojiEvents,
                    label = stringResource(R.string.profile_achievements),
                    trailing = stringResource(R.string.profile_achievements_count, unlocked, achievementsTotal),
                    onClick = onNavigateToAchievements
                )
                ListDivider()
                NavRow(
                    icon = Icons.Rounded.Schedule,
                    label = stringResource(R.string.history_open),
                    onClick = onNavigateToHistory,
                    modifier = Modifier.tourTarget(TourTarget.HISTORY)
                )
            }

            GroupLabel(stringResource(R.string.profile_group_prefs))
            ListCard {
                GoalRow(
                    minutes = goalMinutes,
                    onChange = viewModel::changeGoal
                )
                ListDivider()
                NavRow(
                    icon = Icons.Rounded.IosShare,
                    label = stringResource(R.string.profile_share_card),
                    onClick = { showShareCard = true },
                    modifier = Modifier.tourTarget(TourTarget.SHARE_CARD)
                )
                LocalTour.current?.let { tour ->
                    ListDivider()
                    NavRow(
                        icon = Icons.Rounded.Explore,
                        label = stringResource(R.string.profile_app_tour),
                        onClick = tour.replay
                    )
                }
            }

            GroupLabel(stringResource(R.string.profile_group_privacy))
            ListCard {
                NavRow(
                    icon = Icons.Rounded.PrivacyTip,
                    label = stringResource(R.string.profile_privacy_policy),
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.privacy_policy_url)))
                            )
                        }
                    }
                )
                ListDivider()
                NavRow(
                    icon = Icons.Rounded.DeleteForever,
                    label = stringResource(R.string.profile_delete_account),
                    onClick = deletion::ask
                )
            }

            SignOutCard(onClick = authViewModel::onSignOutClicked)
        }
    }

    // Delete account and data: confirm, work, or explain why nothing (or only part) was deleted.
    when (val ui = deletionState) {
        DeletionUi.Idle -> Unit
        DeletionUi.Confirming -> AlertDialog(
            onDismissRequest = deletion::dismiss,
            containerColor = ZenithSurface,
            title = { Text(stringResource(R.string.delete_account_title)) },
            text = { Text(stringResource(R.string.delete_account_message)) },
            confirmButton = {
                TextButton(onClick = { deletion.confirm(context) }) {
                    Text(stringResource(R.string.delete_account_confirm), color = ZenithRose)
                }
            },
            dismissButton = {
                TextButton(onClick = deletion::dismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        )
        DeletionUi.Working -> AlertDialog(
            onDismissRequest = {},
            containerColor = ZenithSurface,
            title = { Text(stringResource(R.string.delete_account_working)) },
            text = { CircularProgressIndicator(color = ZenithPlatinum, strokeWidth = 1.5.dp, modifier = Modifier.size(32.dp)) },
            confirmButton = {}
        )
        is DeletionUi.Failed -> AlertDialog(
            onDismissRequest = deletion::dismiss,
            containerColor = ZenithSurface,
            title = { Text(stringResource(R.string.delete_account_failed_title)) },
            text = {
                Text(
                    stringResource(
                        when (ui.outcome) {
                            DeletionOutcome.Offline -> R.string.delete_account_offline
                            DeletionOutcome.WrongAccount -> R.string.delete_account_wrong_account
                            DeletionOutcome.DataRemovedAccountRemains -> R.string.delete_account_partial
                            else -> R.string.delete_account_other
                        }
                    )
                )
            },
            confirmButton = { TextButton(onClick = deletion::dismiss) { Text(stringResource(R.string.notice_ok)) } }
        )
    }

    if (showShareCard) {
        ZenithSheet(title = stringResource(R.string.profile_share_card), onDismiss = { showShareCard = false }) {
            ShareCardPreview(
                totalSeconds   = totalSeconds,
                todaySeconds   = todaySeconds,
                weekSeconds    = weekSeconds,
                monthSeconds   = monthSeconds,
                currentStreak  = currentStreak,
                todayBreakdown = todayCategoryBreakdown,
                weekBreakdown  = weekCategoryBreakdown,
                monthBreakdown = monthCategoryBreakdown,
                userName       = displayName
            )
        }
    }
}

private val ShapeLargeList = RoundedCornerShape(20.dp)

// ── Total focus card: the big number, a seven-day bar chart and three small facts ──

@Composable
private fun TotalFocusCard(
    totalSeconds: Int,
    sessions: Int,
    lastSevenDays: List<StripDay>,
    modifier: Modifier = Modifier
) {
    val average = if (sessions == 0) 0 else totalSeconds / sessions
    val chartDescription = stringResource(R.string.profile_week_chart_a11y)
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapeLarge)
            .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
            Column {
                Text(
                    stringResource(R.string.profile_total_focus).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenithMuted
                )
                Text(
                    formatDuration(totalSeconds),
                    style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraLight),
                    color = ZenithPlatinum
                )
            }
            WeekBars(lastSevenDays, modifier = Modifier.semantics { contentDescription = chartDescription })
        }
        HorizontalDivider(color = ZenithBorderSubtle)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(pluralStringResource(R.plurals.profile_sessions_count, sessions, sessions), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
            Text(stringResource(R.string.profile_avg_session, formatDuration(average)), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
            Text(stringResource(R.string.profile_last_7_days), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
        }
    }
}

// Seven small bars, scaled to the busiest day; today is amber.
@Composable
private fun WeekBars(days: List<StripDay>, modifier: Modifier = Modifier) {
    val max = (days.maxOfOrNull { it.seconds } ?: 0).coerceAtLeast(1)
    Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = modifier.width(124.dp).height(40.dp)
    ) {
        days.forEachIndexed { index, day ->
            val fraction = day.seconds.toFloat() / max
            Box(
                Modifier
                    .weight(1f)
                    .height((40 * fraction).coerceAtLeast(3f).dp)
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                    .background(if (index == days.lastIndex) ZenithAmber else ZenithPlatinum.copy(alpha = 0.45f))
            )
        }
    }
}

@Composable
private fun StreakCard(icon: ImageVector, value: String, label: String, accent: Boolean, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(ShapeLarge)
            .background(ZenithSurface)
            .border(1.dp, if (accent) ZenithAmber.copy(alpha = 0.35f) else ZenithBorderSubtle, ShapeLarge)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = if (accent) ZenithAmber else ZenithSilver, modifier = Modifier.size(24.dp))
        Column {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light),
                color = if (accent) ZenithAmber else ZenithPlatinum
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
    }
}

@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = ZenithMuted,
        modifier = Modifier.padding(start = 4.dp, top = 6.dp)
    )
}

@Composable
private fun ListCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLargeList)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapeLargeList),
        content = content
    )
}

@Composable
private fun ListDivider() = HorizontalDivider(color = ZenithBorderSubtle, thickness = 1.dp)

@Composable
private fun NavRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = ZenithPlatinum, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = ZenithMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun GoalRow(minutes: Int, onChange: (Int) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(start = 18.dp, end = 10.dp)
    ) {
        Icon(Icons.Rounded.GpsFixed, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(22.dp))
        Text(
            text = stringResource(R.string.goal_setting_title),
            style = MaterialTheme.typography.bodyLarge,
            color = ZenithPlatinum,
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = { onChange(-DailyGoalLimits.STEP_MINUTES) },
            enabled = minutes > DailyGoalLimits.MIN_MINUTES
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.goal_setting_decrease), tint = ZenithPlatinum)
        }
        Text(
            text = stringResource(R.string.goal_setting_value, minutes),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = ZenithAmber,
            modifier = Modifier.widthIn(min = 56.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        IconButton(
            onClick = { onChange(DailyGoalLimits.STEP_MINUTES) },
            enabled = minutes < DailyGoalLimits.MAX_MINUTES
        ) {
            Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.goal_setting_increase), tint = ZenithPlatinum)
        }
    }
}

// Sign out sits alone in its own card so it is never next to a harmless row.
@Composable
private fun SignOutCard(onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(ShapeLargeList)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithRose.copy(alpha = 0.35f), ShapeLargeList)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp)
    ) {
        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = ZenithRose, modifier = Modifier.size(22.dp))
        Text(
            text = stringResource(R.string.profile_sign_out),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            color = ZenithRose
        )
    }
}
