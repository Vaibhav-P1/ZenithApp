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
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.ui.components.MonthlyHeatmap
import com.example.zenith.ui.components.WeeklyBarChart
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.AnalyticsViewModel
import com.example.zenith.viewmodel.DayData
import com.example.zenith.viewmodel.DayDetail
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// AnalyticsScreen — Three-tab visual productivity dashboard
// ─────────────────────────────────────────────────────────────────────────────

private enum class AnalyticsTab { DAILY, WEEKLY, MONTHLY }

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val today                by viewModel.today.collectAsStateWithLifecycle()
    val todaySeconds         by viewModel.todaySeconds.collectAsStateWithLifecycle()
    val categoryBreakdown    by viewModel.todayCategoryBreakdown.collectAsStateWithLifecycle()
    val todaySessions        by viewModel.todaySessions.collectAsStateWithLifecycle()
    val todayAvgSession      by viewModel.todayAvgSessionSeconds.collectAsStateWithLifecycle()

    val weeklyData           by viewModel.weeklyData.collectAsStateWithLifecycle()
    val weekSeconds          by viewModel.weekSeconds.collectAsStateWithLifecycle()
    val weeklyDailyAvg       by viewModel.weeklyDailyAverageSeconds.collectAsStateWithLifecycle()

    val monthlyHeatmap       by viewModel.monthlyHeatmap.collectAsStateWithLifecycle()
    val monthlyActiveDays    by viewModel.monthlyActiveDaysCount.collectAsStateWithLifecycle()
    val monthlyTotalSeconds  by viewModel.monthlyTotalSeconds.collectAsStateWithLifecycle()
    val totalAllTime         by viewModel.totalAllTime.collectAsStateWithLifecycle()

    val dateDetailMap        by viewModel.dateDetailMap.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(AnalyticsTab.DAILY) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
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
            text      = "${formatSeconds(totalAllTime)} total all-time",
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
                todayAvgSession   = todayAvgSession,
                todaySessions     = todaySessions,
                categoryBreakdown = categoryBreakdown
            )
            AnalyticsTab.WEEKLY  -> WeeklyTab(
                weekSeconds    = weekSeconds,
                weeklyDailyAvg = weeklyDailyAvg,
                weeklyData     = weeklyData,
                dateDetailMap  = dateDetailMap
            )
            AnalyticsTab.MONTHLY -> MonthlyTab(
                today              = today,
                heatmapData        = monthlyHeatmap,
                monthlyActiveDays  = monthlyActiveDays,
                monthlyTotalSeconds = monthlyTotalSeconds,
                dateDetailMap      = dateDetailMap
            )
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

// ── Tab Row ───────────────────────────────────────────────────────────────────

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

// ── Daily Tab ─────────────────────────────────────────────────────────────────

@Composable
private fun DailyTab(
    todaySeconds: Int,
    todayAvgSession: Int,
    todaySessions: List<StudySession>,
    categoryBreakdown: List<CategoryTotal>
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        // Main total card
        StatSectionCard(
            label = "Today's Total Focus Time",
            value = formatSeconds(todaySeconds)
        )

        // Summary stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmallStatCard(
                label    = "Sessions Completed",
                value    = "${todaySessions.size}",
                modifier = Modifier.weight(1f)
            )
            SmallStatCard(
                label    = "Avg Session Length",
                value    = formatSeconds(todayAvgSession),
                modifier = Modifier.weight(1f)
            )
        }

        // Subject breakdown
        if (categoryBreakdown.isNotEmpty()) {
            SectionLabel("Subject Breakdown")

            categoryBreakdown.forEach { item ->
                CategoryBreakdownRow(
                    category      = item.category,
                    seconds       = item.total,
                    totalSeconds  = todaySeconds
                )
            }
        }

        // Today's Session History Log
        SectionLabel("Today's Completed Sessions")

        if (todaySessions.isNotEmpty()) {
            todaySessions.forEach { session ->
                SessionLogRow(session = session)
            }
        } else {
            EmptyState(message = "No sessions recorded today yet")
        }
    }
}

@Composable
private fun SessionLogRow(session: StudySession) {
    val timeFormatted = formatTimestamp(session.startTime)

    Box(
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
            Column {
                Text(
                    text       = session.category,
                    fontSize   = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color      = ZenithPlatinum
                )
                Text(
                    text     = timeFormatted,
                    fontSize = 11.sp,
                    color    = ZenithMuted,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Text(
                text       = formatSeconds(session.durationSeconds),
                fontSize   = 14.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum
            )
        }
    }
}

// ── Weekly Tab ────────────────────────────────────────────────────────────────

@Composable
private fun WeeklyTab(
    weekSeconds: Int,
    weeklyDailyAvg: Int,
    weeklyData: List<DayData>,
    dateDetailMap: Map<String, DayDetail>
) {
    var selectedDay by remember { mutableStateOf<DayData?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmallStatCard(
                label    = "This Week Total",
                value    = formatSeconds(weekSeconds),
                modifier = Modifier.weight(1f)
            )
            SmallStatCard(
                label    = "Daily Average",
                value    = formatSeconds(weeklyDailyAvg),
                modifier = Modifier.weight(1f)
            )
        }

        val bestDay = weeklyData.maxByOrNull { it.seconds }
        if (bestDay != null && bestDay.seconds > 0) {
            StatSectionCard(
                label = "Best Day This Week",
                value = "${bestDay.label}  •  ${formatSeconds(bestDay.seconds)}"
            )
        }

        SectionLabel("Weekly Daily Overview (Tap bar to inspect category breakdown)")

        WeeklyBarChart(
            data        = weeklyData,
            selectedDay = selectedDay,
            onDaySelect = { selectedDay = it },
            modifier    = Modifier.padding(top = 8.dp)
        )

        // Selected Day Details with Category Breakdown
        selectedDay?.let { day ->
            val dayDetail = dateDetailMap[day.dateStr]
            SelectedDayDetailCard(
                dateLabel = "${day.label} (${day.dateStr})",
                dayDetail = dayDetail
            )
        }
    }
}

// ── Monthly Tab ───────────────────────────────────────────────────────────────

@Composable
private fun MonthlyTab(
    today: java.time.LocalDate,
    heatmapData: Map<String, Int>,
    monthlyActiveDays: Int,
    monthlyTotalSeconds: Int,
    dateDetailMap: Map<String, DayDetail>
) {
    var selectedDateStr by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SmallStatCard(
                label    = "Monthly Total",
                value    = formatSeconds(monthlyTotalSeconds),
                modifier = Modifier.weight(1f)
            )
            SmallStatCard(
                label    = "Active Days",
                value    = "$monthlyActiveDays Days",
                modifier = Modifier.weight(1f)
            )
        }

        SectionLabel("Monthly Activity Heatmap (Tap day cell to inspect category breakdown)")

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            MonthlyHeatmap(
                data        = heatmapData,
                today       = today,
                onDaySelect = { dateStr, _ ->
                    selectedDateStr = dateStr
                }
            )
        }

        selectedDateStr?.let { dateStr ->
            val dayDetail = dateDetailMap[dateStr]
            SelectedDayDetailCard(
                dateLabel = "Date: $dateStr",
                dayDetail = dayDetail
            )
        }

        HeatmapLegend()
    }
}

// ── Selected Day Detailed Breakdown Card ──────────────────────────────────────

@Composable
private fun SelectedDayDetailCard(
    dateLabel: String,
    dayDetail: DayDetail?
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(16.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text       = dateLabel,
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color      = ZenithPlatinum
                    )
                    Text(
                        text     = if (dayDetail != null && dayDetail.totalSeconds > 0)
                            "${dayDetail.categories.size} subject(s) studied"
                        else
                            "No study sessions recorded",
                        fontSize = 11.sp,
                        color    = ZenithMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Text(
                    text       = formatSeconds(dayDetail?.totalSeconds ?: 0),
                    fontSize   = 18.sp,
                    fontWeight = FontWeight.Light,
                    color      = ZenithPlatinum
                )
            }

            if (dayDetail != null && dayDetail.categories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text          = "Category Breakdown",
                    fontSize      = 11.sp,
                    color         = ZenithMuted,
                    letterSpacing = 0.8.sp
                )
                Spacer(modifier = Modifier.height(8.dp))

                dayDetail.categories.forEach { catItem ->
                    val fraction = if (dayDetail.totalSeconds > 0)
                        catItem.seconds.toFloat() / dayDetail.totalSeconds
                    else 0f
                    val percent = (fraction * 100).toInt()

                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text     = catItem.category,
                                fontSize = 13.sp,
                                color    = ZenithSilver
                            )
                            Text(
                                text     = "${formatSeconds(catItem.seconds)} ($percent%)",
                                fontSize = 12.sp,
                                color    = ZenithMuted
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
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
                                    .background(ZenithPlatinum)
                            )
                        }
                    }
                }
            }
        }
    }
}

// ── Reusable Small Composables ────────────────────────────────────────────────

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
                text          = label,
                fontSize      = 11.sp,
                color         = ZenithMuted,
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
private fun SmallStatCard(label: String, value: String, modifier: Modifier = Modifier) {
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
            Text(
                text       = value,
                fontSize   = 20.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum,
                modifier   = Modifier.padding(top = 4.dp)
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
    val percent  = (fraction * 100).toInt()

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
                text     = "${formatSeconds(seconds)} ($percent%)",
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
            .padding(vertical = 24.dp),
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

// ── Formatters ────────────────────────────────────────────────────────────────

private fun formatSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m"
        else  -> "0m"
    }
}

private fun formatTimestamp(timestamp: Long): String {
    if (timestamp == 0L) return ""
    return Instant.ofEpochMilli(timestamp)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("hh:mm a"))
}