package com.example.zenith.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
// ProfileScreen — user stats overview + shareable card trigger
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    authViewModel: AuthViewModel = hiltViewModel(),
    onNavigateToAchievements: () -> Unit = {}
) {
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val user = (authState as? AuthState.LoggedIn)?.user
    val totalSeconds      by viewModel.totalSeconds.collectAsStateWithLifecycle()
    val currentStreak     by viewModel.currentStreak.collectAsStateWithLifecycle()
    val longestStreak     by viewModel.longestStreak.collectAsStateWithLifecycle()
    val topCategories     by viewModel.topCategories.collectAsStateWithLifecycle()
    val todaySeconds      by viewModel.todaySeconds.collectAsStateWithLifecycle()
    val totalSessions     by viewModel.totalSessions.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
//        Spacer(modifier = Modifier.height(56.dp))

        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

        // ── User info from Google account ─────────────────────────────────
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(50.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text      = user?.displayName?.firstOrNull()?.toString() ?: "Z",
                fontSize  = 28.sp,
                fontWeight = FontWeight.Light,
                color     = ZenithPlatinum
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text       = user?.displayName ?: "Zenith Student",
            fontSize   = 20.sp,
            fontWeight = FontWeight.Light,
            color      = ZenithPlatinum
        )

        Text(
            text     = user?.email ?: "",
            fontSize = 13.sp,
            color    = ZenithMuted,
            modifier = Modifier.padding(top = 2.dp)
        )

        Text(
            text     = "$totalSessions sessions completed",
            fontSize = 13.sp,
            color    = ZenithMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // ── All-time stats ────────────────────────────────────────────────
        SectionLabel("All-time stats")
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileStatCard(
                label    = "Total hours",
                value    = "${totalSeconds / 3600}h",
                modifier = Modifier.weight(1f)
            )
            ProfileStatCard(
                label    = "Best streak",
                value    = "${longestStreak}d",
                modifier = Modifier.weight(1f),
                color    = ZenithAmber
            )
            ProfileStatCard(
                label    = "Current",
                value    = "${currentStreak}d 🔥",
                modifier = Modifier.weight(1f),
                color    = ZenithAmber
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Top categories ────────────────────────────────────────────────
        if (topCategories.isNotEmpty()) {
            SectionLabel("Top subjects")
            Spacer(modifier = Modifier.height(12.dp))

            topCategories.take(5).forEach { category ->
                TopCategoryRow(
                    category     = category,
                    maxSeconds   = topCategories.first().total
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // ── Share card section ────────────────────────────────────────────
        SectionLabel("Share your progress")
        Spacer(modifier = Modifier.height(12.dp))

        ShareCardPreview(
            totalSeconds  = totalSeconds,
            todaySeconds  = todaySeconds,
            currentStreak = currentStreak
        )

        Spacer(modifier = Modifier.height(32.dp))

        // ── Sign out ──────────────────────────────────────────────────────
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50.dp))
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
                .clickable { authViewModel.signOut() }
                .padding(vertical = 14.dp)
        ) {
            Text(
                text      = "Sign out",
                fontSize  = 14.sp,
                color     = ZenithRose,
                fontWeight = FontWeight.Normal
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// COMPONENTS
// ─────────────────────────────────────────────────────────────────────────────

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
    color: androidx.compose.ui.graphics.Color = ZenithPlatinum
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text       = value,
                fontSize   = 22.sp,
                fontWeight = FontWeight.Light,
                color      = color
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text     = label,
                fontSize = 10.sp,
                color    = ZenithMuted
            )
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
                    text     = "${hours}h ${minutes}m",
                    fontSize = 13.sp,
                    color    = ZenithSilver
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(ZenithBorderSubtle)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(2.dp)
                        .background(ZenithPlatinum.copy(alpha = 0.6f))
                )
            }
        }
    }
}