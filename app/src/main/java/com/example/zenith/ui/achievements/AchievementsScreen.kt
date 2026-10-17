package com.example.zenith.ui.screens.achievements

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AchievementsViewModel

// ─────────────────────────────────────────────────────────────────────────────
// AchievementsScreen
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun AchievementsScreen(
    viewModel: AchievementsViewModel = hiltViewModel()
) {
    val achievements   by viewModel.achievements.collectAsStateWithLifecycle()
    val currentStreak  by viewModel.currentStreak.collectAsStateWithLifecycle()
    val longestStreak  by viewModel.longestStreak.collectAsStateWithLifecycle()
    val totalSeconds   by viewModel.totalSeconds.collectAsStateWithLifecycle()

    val unlockedCount  = achievements.count { it.isUnlocked }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
//        Spacer(modifier = Modifier.height(56.dp))

        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

        // ── Header ────────────────────────────────────────────────────────
        Text(
            text          = "Achievements",
            fontSize      = 22.sp,
            fontWeight    = FontWeight.Light,
            color         = ZenithPlatinum,
            letterSpacing = 0.5.sp
        )
        Text(
            text     = "$unlockedCount of ${achievements.size} unlocked",
            fontSize = 13.sp,
            color    = ZenithMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        // ── Streak card ───────────────────────────────────────────────────
        StreakCard(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalHours    = totalSeconds / 3600
        )

        Spacer(modifier = Modifier.height(28.dp))

        // ── Achievement sections ──────────────────────────────────────────
        AchievementSection(
            title        = "Total hours",
            achievements = achievements.filter {
                it.category == AchievementCategory.HOURS
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AchievementSection(
            title        = "Streaks",
            achievements = achievements.filter {
                it.category == AchievementCategory.STREAK
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AchievementSection(
            title        = "Subject mastery",
            achievements = achievements.filter {
                it.category == AchievementCategory.SUBJECT
            }
        )

        Spacer(modifier = Modifier.height(24.dp))

        AchievementSection(
            title        = "Daily goal",
            achievements = achievements.filter {
                it.category == AchievementCategory.GOAL
            }
        )

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ── Streak card ───────────────────────────────────────────────────────────────

@Composable
private fun StreakCard(
    currentStreak: Int,
    longestStreak: Int,
    totalHours: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(20.dp))
            .padding(20.dp)
    ) {
        Column {
            Text(
                text          = "Streak",
                fontSize      = 11.sp,
                color         = ZenithMuted,
                letterSpacing = 0.8.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Current streak
                StreakStat(
                    value    = currentStreak.toString(),
                    label    = "Current",
                    color    = ZenithAmber,
                    modifier = Modifier.weight(1f)
                )
                // Longest streak
                StreakStat(
                    value    = longestStreak.toString(),
                    label    = "Longest",
                    color    = ZenithPlatinum,
                    modifier = Modifier.weight(1f)
                )
                // Total hours
                StreakStat(
                    value    = totalHours.toString(),
                    label    = "Total hrs",
                    color    = ZenithEmerald,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Streak milestone dots
            StreakMilestones(currentStreak = currentStreak)
        }
    }
}

@Composable
private fun StreakStat(
    value: String,
    label: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier            = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text       = value,
            fontSize   = 28.sp,
            fontWeight = FontWeight.Light,
            color      = color
        )
        Text(
            text     = label,
            fontSize = 11.sp,
            color    = ZenithMuted
        )
    }
}

@Composable
private fun StreakMilestones(currentStreak: Int) {
    val milestones = listOf(3, 7, 30, 100)

    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        milestones.forEach { milestone ->
            val reached = currentStreak >= milestone
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(
                            if (reached) ZenithAmberDim else ZenithSurfaceVar
                        )
                        .border(
                            1.dp,
                            if (reached) ZenithAmber.copy(alpha = 0.5f)
                            else ZenithBorderSubtle,
                            RoundedCornerShape(50.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text      = if (reached) "✓" else "$milestone",
                        fontSize  = if (reached) 14.sp else 10.sp,
                        color     = if (reached) ZenithAmber else ZenithMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text     = "${milestone}d",
                    fontSize = 10.sp,
                    color    = ZenithMuted
                )
            }
        }
    }
}

// ── Achievement section ───────────────────────────────────────────────────────

@Composable
private fun AchievementSection(
    title: String,
    achievements: List<Achievement>
) {
    Column {
        Text(
            text          = title,
            fontSize      = 11.sp,
            color         = ZenithMuted,
            letterSpacing = 0.8.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Non-scrollable grid — parent Column is scrollable
        // We use a fixed 2-column layout with manual chunking
        achievements.chunked(2).forEach { rowItems ->
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { achievement ->
                    AchievementBadge(
                        achievement = achievement,
                        modifier    = Modifier.weight(1f)
                    )
                }
                // Fill empty space if odd number
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

// ── Single achievement badge ──────────────────────────────────────────────────

@Composable
private fun AchievementBadge(
    achievement: Achievement,
    modifier: Modifier = Modifier
) {
    val isUnlocked = achievement.isUnlocked

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(
                width = 1.dp,
                color = if (isUnlocked) ZenithBorderMid else ZenithBorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .alpha(if (isUnlocked) 1f else 0.5f)    // locked = dimmed
            .padding(16.dp)
    ) {
        Column {
            // Icon area — emoji for now, custom icons in polish phase
            Text(
                text     = achievementEmoji(achievement.id),
                fontSize = 28.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text       = achievement.title,
                fontSize   = 13.sp,
                fontWeight = FontWeight.Medium,
                color      = if (isUnlocked) ZenithPlatinum else ZenithSilver
            )

            Text(
                text     = achievement.description,
                fontSize = 11.sp,
                color    = ZenithMuted,
                modifier = Modifier.padding(top = 2.dp),
                lineHeight = 15.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(ZenithBorderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(achievement.progress)
                        .height(2.dp)
                        .background(
                            if (isUnlocked) ZenithEmerald
                            else ZenithSilver.copy(alpha = 0.4f)
                        )
                )
            }

            if (isUnlocked) {
                Text(
                    text     = "Unlocked",
                    fontSize = 10.sp,
                    color    = ZenithEmerald,
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                Text(
                    text     = "${(achievement.progress * 100).toInt()}%",
                    fontSize = 10.sp,
                    color    = ZenithMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

private fun achievementEmoji(id: String): String = when {
    id.startsWith("hours_1000") -> "👑"
    id.startsWith("hours_500")  -> "💎"
    id.startsWith("hours_100")  -> "🏆"
    id.startsWith("hours_50")   -> "⚡"
    id.startsWith("hours_10")   -> "🔥"
    id.startsWith("hours_1")    -> "✨"
    id.startsWith("streak_100") -> "🌟"
    id.startsWith("streak_30")  -> "💫"
    id.startsWith("streak_7")   -> "⚔️"
    id.startsWith("streak_3")   -> "🎯"
    id.startsWith("subject_100") -> "🎓"
    id.startsWith("subject_50")  -> "📚"
    id.startsWith("subject_10")  -> "📖"
    else -> "🏅"
}