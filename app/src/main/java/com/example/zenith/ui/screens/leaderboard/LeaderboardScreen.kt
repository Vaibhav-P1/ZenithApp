package com.example.zenith.ui.screens.leaderboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.LeaderboardViewModel
import androidx.compose.material3.CircularProgressIndicator

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardScreen
//
// What you'll learn:
//   • LazyColumn — efficient vertical list, only renders visible items
//   • itemsIndexed — like items but also gives you the index
//   • Conditional styling — rank 1/2/3 get special treatment
// ─────────────────────────────────────────────────────────────────────────────

// Add isLoading to the screen
@Composable
fun LeaderboardScreen(
    viewModel: LeaderboardViewModel = hiltViewModel()
) {
    val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
    val entries        by viewModel.leaderboardEntries.collectAsStateWithLifecycle()
    val isLoading      by viewModel.isLoading.collectAsStateWithLifecycle()
    val loadError      by viewModel.loadError.collectAsStateWithLifecycle()

    val myEntry = entries.firstOrNull { it.isCurrentUser }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
    ) {
//        Spacer(modifier = Modifier.height(56.dp))

        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Text(
                text          = "Leaderboard",
                fontSize      = 22.sp,
                fontWeight    = FontWeight.Light,
                color         = ZenithPlatinum,
                letterSpacing = 0.5.sp
            )
            Text(
                text     = "Real-time global rankings",
                fontSize = 13.sp,
                color    = ZenithMuted,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        PeriodTabRow(
            selectedPeriod = selectedPeriod,
            onPeriodSelect = viewModel::onPeriodSelect
        )

        Spacer(modifier = Modifier.height(20.dp))

        when {
            // Loading state
            isLoading -> {
                Box(
                    modifier         = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color       = ZenithPlatinum,
                        strokeWidth = 1.5.dp,
                        modifier    = Modifier.size(32.dp)
                    )
                }
            }

            // The board could not be loaded: say so and offer a retry (never show it as "empty")
            loadError -> {
                Box(
                    modifier         = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text     = androidx.compose.ui.res.stringResource(com.example.zenith.R.string.leaderboard_error_title),
                            fontSize = 16.sp,
                            color    = ZenithSilver
                        )
                        Text(
                            text     = androidx.compose.ui.res.stringResource(com.example.zenith.R.string.leaderboard_error_message),
                            fontSize = 13.sp,
                            color    = ZenithMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        androidx.compose.material3.TextButton(
                            onClick  = viewModel::retry,
                            modifier = Modifier.padding(top = 12.dp)
                        ) {
                            Text(androidx.compose.ui.res.stringResource(com.example.zenith.R.string.action_retry))
                        }
                    }
                }
            }

            // Empty state — no one has studied this period yet
            entries.isEmpty() -> {
                Box(
                    modifier         = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text     = "No entries yet",
                            fontSize = 16.sp,
                            color    = ZenithSilver
                        )
                        Text(
                            text     = "Complete a session to appear here",
                            fontSize = 13.sp,
                            color    = ZenithMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }

            // Data loaded
            else -> {
                myEntry?.let { entry ->
                    YourRankCard(
                        entry    = entry,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                }

                LazyColumn(
                    contentPadding      = PaddingValues(
                        start  = 24.dp,
                        end    = 24.dp,
                        bottom = 32.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(entries) { _, entry ->
                        LeaderboardRow(entry = entry)
                    }
                }
            }
        }
    }
}

// ── Period tabs ───────────────────────────────────────────────────────────────

@Composable
private fun PeriodTabRow(
    selectedPeriod: LeaderboardPeriod,
    onPeriodSelect: (LeaderboardPeriod) -> Unit
) {
    LazyColumn(
        modifier = Modifier.height(40.dp)  // fixed height row
    ) {
        item {
            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LeaderboardPeriod.entries.forEach { period ->
                    val isSelected = period == selectedPeriod

                    val bgColor by animateColorAsState(
                        targetValue   = if (isSelected) ZenithPlatinum
                        else ZenithSurfaceVar,
                        animationSpec = tween(200),
                        label         = "periodBg"
                    )
                    val textColor by animateColorAsState(
                        targetValue   = if (isSelected) ZenithBlack
                        else ZenithMuted,
                        animationSpec = tween(200),
                        label         = "periodText"
                    )

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(bgColor)
                            .border(
                                1.dp,
                                if (isSelected) Color.Transparent
                                else ZenithBorderSubtle,
                                RoundedCornerShape(50.dp)
                            )
                            .clickable { onPeriodSelect(period) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = when (period) {
                                LeaderboardPeriod.DAILY    -> "Today"
                                LeaderboardPeriod.WEEKLY   -> "Week"
                                LeaderboardPeriod.MONTHLY  -> "Month"
                                LeaderboardPeriod.ALL_TIME -> "All Time"
                            },
                            fontSize   = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Medium
                            else FontWeight.Normal,
                            color      = textColor
                        )
                    }
                }
            }
        }
    }
}

// ── Your rank card — highlighted at top ──────────────────────────────────────

@Composable
private fun YourRankCard(
    entry: LeaderboardEntry,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Rank badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithBorderSubtle)
                ) {
                    Text(
                        text       = "#${entry.rank}",
                        fontSize   = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color      = ZenithPlatinum
                    )
                }

                Column {
                    Text(
                        text       = "Your rank",
                        fontSize   = 11.sp,
                        color      = ZenithMuted
                    )
                    Text(
                        text       = entry.displayName,
                        fontSize   = 15.sp,
                        fontWeight = FontWeight.Normal,
                        color      = ZenithPlatinum
                    )
                }
            }

            Text(
                text       = formatSeconds(entry.totalSeconds),
                fontSize   = 16.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum
            )
        }
    }
}

// ── Single leaderboard row ────────────────────────────────────────────────────

@Composable
private fun LeaderboardRow(
    entry: LeaderboardEntry
) {
    // Special treatment for top 3
    val rankColor = when (entry.rank) {
        1    -> Color(0xFFFFD700)   // gold
        2    -> Color(0xFFC0C0C0)   // silver
        3    -> Color(0xFFCD7F32)   // bronze
        else -> ZenithMuted
    }

    val containerBg = when {
        entry.isCurrentUser -> ZenithSurfaceVar
        entry.rank <= 3     -> ZenithSurfaceVar
        else                -> Color.Transparent
    }

    val borderColor = when {
        entry.isCurrentUser -> ZenithBorderMid
        entry.rank == 1     -> Color(0xFFFFD700).copy(alpha = 0.3f)
        entry.rank == 2     -> Color(0xFFC0C0C0).copy(alpha = 0.2f)
        entry.rank == 3     -> Color(0xFFCD7F32).copy(alpha = 0.2f)
        else                -> ZenithBorderSubtle
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(containerBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Rank number / medal
                Box(
                    contentAlignment = Alignment.Center,
                    modifier         = Modifier.width(32.dp)
                ) {
                    Text(
                        text = when (entry.rank) {
                            1    -> "🥇"
                            2    -> "🥈"
                            3    -> "🥉"
                            else -> "#${entry.rank}"
                        },
                        fontSize   = if (entry.rank <= 3) 20.sp else 13.sp,
                        fontWeight = FontWeight.Medium,
                        color      = rankColor
                    )
                }

                // Avatar circle + name
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Avatar — first letter of name
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(50.dp))
                            .background(
                                if (entry.isCurrentUser) ZenithBorderMid
                                else ZenithSurfaceVar
                            )
                            .border(
                                1.dp,
                                if (entry.isCurrentUser) ZenithBorderStrong
                                else ZenithBorderSubtle,
                                RoundedCornerShape(50.dp)
                            )
                    ) {
                        Text(
                            text       = entry.displayName.first().toString(),
                            fontSize   = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color      = if (entry.isCurrentUser) ZenithPlatinum
                            else ZenithSilver
                        )
                    }

                    Column {
                        Text(
                            text       = entry.displayName,
                            fontSize   = 14.sp,
                            fontWeight = if (entry.isCurrentUser) FontWeight.Medium
                            else FontWeight.Normal,
                            color      = if (entry.isCurrentUser) ZenithPlatinum
                            else ZenithSilver
                        )
                        if (entry.isCurrentUser) {
                            Text(
                                text     = "you",
                                fontSize = 10.sp,
                                color    = ZenithMuted
                            )
                        }
                    }
                }
            }

            // Study time
            Text(
                text       = formatSeconds(entry.totalSeconds),
                fontSize   = 14.sp,
                fontWeight = FontWeight.Light,
                color      = if (entry.isCurrentUser) ZenithPlatinum
                else ZenithSilver
            )
        }
    }
}



// ── Formatter ─────────────────────────────────────────────────────────────────

private fun formatSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}