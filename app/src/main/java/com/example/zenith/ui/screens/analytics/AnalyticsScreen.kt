package com.example.zenith.ui.screens.analytics

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.ui.components.MonthlyHeatmap
import com.example.zenith.ui.components.WeeklyBarChart
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AnalyticsViewModel
import com.example.zenith.viewmodel.DayData

// ─────────────────────────────────────────────────────────────────────────────
// AnalyticsScreen — three tab views of study data
// ─────────────────────────────────────────────────────────────────────────────

private enum class AnalyticsTab { DAILY, WEEKLY, MONTHLY }

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val todaySeconds     by viewModel.todaySeconds.collectAsStateWithLifecycle()
    val categoryBreakdown by viewModel.todayCategoryBreakdown.collectAsStateWithLifecycle()
    val weeklyData       by viewModel.weeklyData.collectAsStateWithLifecycle()
    val weekSeconds      by viewModel.weekSeconds.collectAsStateWithLifecycle()
    val monthlyHeatmap   by viewModel.monthlyHeatmap.collectAsStateWithLifecycle()
    val totalAllTime     by viewModel.totalAllTime.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AnalyticsTab.DAILY) }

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
            text          = "Analytics",
            fontSize      = 22.sp,
            fontWeight    = FontWeight.Light,
            color         = ZenithPlatinum,
            letterSpacing = 0.5.sp
        )

        Text(
            text      = formatSeconds(totalAllTime) + " total",
            fontSize  = 13.sp,
            color     = ZenithMuted,
            modifier  = Modifier.padding(top = 4.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        // ── Tab selector ──────────────────────────────────────────────────
        AnalyticsTabRow(
            selectedTab = selectedTab,
            onTabSelect = { selectedTab = it }
        )

        Spacer(modifier = Modifier.height(28.dp))

        // ── Tab content ───────────────────────────────────────────────────
        when (selectedTab) {
            AnalyticsTab.DAILY   -> DailyTab(
                todaySeconds      = todaySeconds,
                categoryBreakdown = categoryBreakdown
            )
            AnalyticsTab.WEEKLY  -> WeeklyTab(
                weekSeconds = weekSeconds,
                weeklyData  = weeklyData
            )
            AnalyticsTab.MONTHLY -> MonthlyTab(
                heatmapData = monthlyHeatmap
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ── Tab row ───────────────────────────────────────────────────────────────────

@Composable
private fun AnalyticsTabRow(
    selectedTab: AnalyticsTab,
    onTabSelect: (AnalyticsTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        AnalyticsTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab

            val bgColor by animateColorAsState(
                targetValue   = if (isSelected) ZenithPlatinum else Color.Transparent,
                animationSpec = tween(200),
                label         = "tabBg"
            )
            val textColor by animateColorAsState(
                targetValue   = if (isSelected) ZenithBlack else ZenithMuted,
                animationSpec = tween(200),
                label         = "tabText"
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50.dp))
                    .background(bgColor)
                    .clickable { onTabSelect(tab) }
                    .padding(vertical = 10.dp)
            ) {
                Text(
                    text       = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                    fontSize   = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color      = textColor
                )
            }
        }
    }
}

// ── Daily tab ─────────────────────────────────────────────────────────────────

@Composable
private fun DailyTab(
    todaySeconds: Int,
    categoryBreakdown: List<CategoryTotal>
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        // Total today card
        StatSectionCard(
            label = "Today's total",
            value = formatSeconds(todaySeconds)
        )

        // Subject breakdown
        if (categoryBreakdown.isNotEmpty()) {
            SectionLabel("Subject breakdown")

            categoryBreakdown.forEach { item ->
                CategoryBreakdownRow(
                    category      = item.category,
                    seconds       = item.total,
                    totalSeconds  = todaySeconds
                )
            }
        } else {
            EmptyState(message = "No sessions today yet")
        }
    }
}

// ── Weekly tab ────────────────────────────────────────────────────────────────

@Composable
private fun WeeklyTab(
    weekSeconds: Int,
    weeklyData: List<DayData>
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        StatSectionCard(
            label = "This week",
            value = formatSeconds(weekSeconds)
        )

        val bestDay = weeklyData.maxByOrNull { it.seconds }
        if (bestDay != null && bestDay.seconds > 0) {
            StatSectionCard(
                label = "Best day",
                value = "${bestDay.label}  ${formatSeconds(bestDay.seconds)}"
            )
        }

        SectionLabel("Daily breakdown")

        WeeklyBarChart(
            data     = weeklyData,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

// ── Monthly tab ───────────────────────────────────────────────────────────────

@Composable
private fun MonthlyTab(
    heatmapData: Map<String, Int>
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        SectionLabel("This month")

        // Heatmap
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            MonthlyHeatmap(data = heatmapData)
        }

        // Intensity legend
        HeatmapLegend()
    }
}

// ── Reusable small composables ────────────────────────────────────────────────

@Composable
private fun StatSectionCard(label: String, value: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .padding(20.dp)
    ) {
        Column {
            Text(
                text      = label,
                fontSize  = 11.sp,
                color     = ZenithMuted,
                letterSpacing = 0.8.sp
            )
            Text(
                text       = value,
                fontSize   = 26.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum,
                modifier   = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text          = text,
        fontSize      = 11.sp,
        color         = ZenithMuted,
        letterSpacing = 0.8.sp
    )
}

@Composable
private fun CategoryBreakdownRow(
    category: String,
    seconds: Int,
    totalSeconds: Int
) {
    val fraction = if (totalSeconds > 0) seconds.toFloat() / totalSeconds else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Text(
                text       = category,
                fontSize   = 14.sp,
                fontWeight = FontWeight.Normal,
                color      = ZenithPlatinum
            )
            Text(
                text     = formatSeconds(seconds),
                fontSize = 14.sp,
                color    = ZenithSilver
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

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
                    .fillMaxWidth(fraction)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(ZenithPlatinum)
            )
        }
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        modifier         = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text     = message,
            fontSize = 13.sp,
            color    = ZenithMuted
        )
    }
}

@Composable
private fun HeatmapLegend() {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment     = Alignment.CenterVertically
    ) {
        Text(
            text     = "Less",
            fontSize = 10.sp,
            color    = ZenithMuted
        )
        Spacer(modifier = Modifier.width(6.dp))
        listOf(0.0f, 0.25f, 0.5f, 0.75f, 1.0f).forEach { alpha ->
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .size(12.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        if (alpha == 0f) ZenithSurfaceVar
                        else ZenithPlatinum.copy(alpha = alpha)
                    )
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text     = "More",
            fontSize = 10.sp,
            color    = ZenithMuted
        )
    }
}

// ── Formatter ─────────────────────────────────────────────────────────────────

private fun formatSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return "${h}h ${m}m"
}