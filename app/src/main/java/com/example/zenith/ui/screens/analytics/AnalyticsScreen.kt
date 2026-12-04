package com.example.zenith.ui.screens.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.domain.stats.MonthWindow
import com.example.zenith.domain.stats.PeriodTotals
import com.example.zenith.domain.stats.SubjectTotal
import com.example.zenith.ui.components.MonthlyHeatmap
import com.example.zenith.ui.components.animatedCount
import com.example.zenith.ui.components.animatedFill
import com.example.zenith.ui.components.WeeklyBarChart
import com.example.zenith.ui.components.ZenithSegmentedControl
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.formatDuration
import com.example.zenith.ui.util.rememberHaptics
import com.example.zenith.viewmodel.AnalyticsViewModel
import com.example.zenith.viewmodel.DayData
import com.example.zenith.viewmodel.DayDetail
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// AnalyticsScreen — Day / Week / Month. Each tab leads with one big number, then the
// chart or breakdown that explains it.
// ─────────────────────────────────────────────────────────────────────────────

private enum class AnalyticsTab(val labelRes: Int) {
    DAILY(R.string.analytics_tab_day),
    WEEKLY(R.string.analytics_tab_week),
    MONTHLY(R.string.analytics_tab_month)
}

@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val today                by viewModel.today.collectAsStateWithLifecycle()
    val dayReport            by viewModel.dayReport.collectAsStateWithLifecycle()
    val dayStrip             by viewModel.dayStrip.collectAsStateWithLifecycle()
    val nowMillis            by viewModel.nowMillis.collectAsStateWithLifecycle()

    val weeklyData           by viewModel.weeklyData.collectAsStateWithLifecycle()
    val weekSeconds          by viewModel.weekSeconds.collectAsStateWithLifecycle()
    val lastWeekSeconds      by viewModel.lastWeekSeconds.collectAsStateWithLifecycle()
    val weekSubjects         by viewModel.weekSubjectBreakdown.collectAsStateWithLifecycle()
    val goalSeconds          by viewModel.dailyGoalSeconds.collectAsStateWithLifecycle()

    val monthWindow          by viewModel.monthWindow.collectAsStateWithLifecycle()
    val monthlyHeatmap       by viewModel.monthlyHeatmap.collectAsStateWithLifecycle()
    val monthlyActiveDays    by viewModel.monthlyActiveDaysCount.collectAsStateWithLifecycle()
    val monthlyTotalSeconds  by viewModel.monthlyTotalSeconds.collectAsStateWithLifecycle()

    val lastMonthSeconds     by viewModel.lastMonthSeconds.collectAsStateWithLifecycle()
    val monthSubjects        by viewModel.monthSubjectBreakdown.collectAsStateWithLifecycle()
    val monthGoalMetDays     by viewModel.monthGoalMetDays.collectAsStateWithLifecycle()
    val monthDaysSoFar       by viewModel.monthDaysSoFar.collectAsStateWithLifecycle()

    val dateDetailMap        by viewModel.dateDetailMap.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(AnalyticsTab.DAILY) }

    Box(modifier = Modifier.fillMaxSize().background(ZenithBlack), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZenithSpacing.gutter)
                .padding(top = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.nav_analytics),
                style = MaterialTheme.typography.headlineSmall,
                color = ZenithPlatinum
            )

            ZenithSegmentedControl(
                options = AnalyticsTab.entries,
                selected = selectedTab,
                label = { stringResource(it.labelRes) },
                onSelect = { selectedTab = it }
            )

            when (selectedTab) {
                AnalyticsTab.DAILY -> dayReport?.let { report ->
                    DayTab(
                        report = report,
                        strip = dayStrip,
                        today = today,
                        nowMillis = nowMillis,
                        zone = viewModel.zoneId,
                        onSelect = { date -> viewModel.selectDate(if (date == today) null else date) }
                    )
                }
                AnalyticsTab.WEEKLY -> WeeklyTab(
                    weekSeconds = weekSeconds,
                    lastWeekSeconds = lastWeekSeconds,
                    weeklyData = weeklyData,
                    goalSeconds = goalSeconds,
                    subjects = weekSubjects,
                    dateDetailMap = dateDetailMap
                )
                AnalyticsTab.MONTHLY -> MonthlyTab(
                    today = today,
                    window = monthWindow,
                    onPrevious = viewModel::previousMonth,
                    onNext = viewModel::nextMonth,
                    heatmapData = monthlyHeatmap,
                    activeDays = monthlyActiveDays,
                    daysSoFar = monthDaysSoFar,
                    goalMetDays = monthGoalMetDays,
                    totalSeconds = monthlyTotalSeconds,
                    lastMonthSeconds = lastMonthSeconds,
                    subjects = monthSubjects,
                    dateDetailMap = dateDetailMap
                )
            }
        }
    }
}

// ── Hero number ───────────────────────────────────────────────────────────────

@Composable
internal fun Hero(label: String, seconds: Int, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
            Text(
                // counts up on open and when the tab or day changes
                text = formatDuration(animatedCount(seconds)),
                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraLight),
                color = ZenithPlatinum
            )
        }
        trailing?.invoke()
    }
}

// "+1h 05m vs last week" in green; a drop is shown quietly in grey, never in red.
@Composable
internal fun DeltaChip(current: Int, previous: Int, text: @Composable (String) -> String) {
    if (previous <= 0 || current == previous) return
    val up = current > previous
    val tint = if (up) ZenithEmerald else ZenithSilver
    val fill = if (up) ZenithEmeraldDim else ZenithSurfaceVar
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.clip(ShapePill).background(fill).padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = if (up) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = text(formatDuration(kotlin.math.abs(current - previous))),
            style = MaterialTheme.typography.labelLarge,
            color = tint
        )
    }
}

// ── Day ───────────────────────────────────────────────────────────────────────

// ── Week ──────────────────────────────────────────────────────────────────────

@Composable
private fun WeeklyTab(
    weekSeconds: Int,
    lastWeekSeconds: Int,
    weeklyData: List<DayData>,
    goalSeconds: Int,
    subjects: List<SubjectTotal>,
    dateDetailMap: Map<String, DayDetail>
) {
    var selectedDate by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedDay = weeklyData.firstOrNull { it.dateStr == selectedDate }

    Hero(stringResource(R.string.analytics_hero_week), weekSeconds) {
        DeltaChip(weekSeconds, lastWeekSeconds) { amount -> stringResource(R.string.analytics_vs_last_week, amount) }
    }

    Card(shape = ShapeLargeCard) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 12.dp)) {
            WeeklyBarChart(
                data = weeklyData,
                goalSeconds = goalSeconds,
                selectedDay = selectedDay,
                onDaySelect = { selectedDate = if (selectedDate == it.dateStr) null else it.dateStr }
            )
            val best = weeklyData.maxByOrNull { it.seconds }
            if (best != null && best.seconds > 0) {
                Text(
                    text = stringResource(
                        R.string.analytics_best_day,
                        LocalDate.parse(best.dateStr).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                        formatDuration(best.seconds)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZenithSilver,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }

    selectedDay?.let { day ->
        SelectedDayCard(
            title = LocalDate.parse(day.dateStr).format(DAY_FORMAT),
            detail = dateDetailMap[day.dateStr]
        )
    }

    if (subjects.isNotEmpty()) SubjectBars(subjects, weekSeconds)
}

// ── Month ─────────────────────────────────────────────────────────────────────

@Composable
private fun MonthlyTab(
    today: LocalDate,
    window: MonthWindow,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    heatmapData: Map<String, Int>,
    activeDays: Int,
    daysSoFar: Int,
    goalMetDays: Int,
    totalSeconds: Int,
    lastMonthSeconds: Int,
    subjects: List<SubjectTotal>,
    dateDetailMap: Map<String, DayDetail>
) {
    // A day picked in one month means nothing in another: forget it when the month changes.
    var selectedDateStr by rememberSaveable(window.month.toString()) { mutableStateOf<String?>(null) }
    val locale = Locale.getDefault()
    val lastMonthName = window.previous.month.getDisplayName(TextStyle.FULL, locale)

    MonthPicker(window = window, onPrevious = onPrevious, onNext = onNext)

    Hero(
        if (window.isCurrent) stringResource(R.string.analytics_hero_month)
        else window.month.month.getDisplayName(TextStyle.FULL, locale).uppercase(locale),
        totalSeconds
    ) {
        DeltaChip(totalSeconds, lastMonthSeconds) { amount ->
            stringResource(R.string.analytics_vs_month, amount, lastMonthName)
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard(
            label = stringResource(R.string.analytics_active_days),
            value = stringResource(R.string.analytics_x_of_y, activeDays, daysSoFar),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = stringResource(R.string.analytics_daily_average),
            value = formatDuration(PeriodTotals.dailyAverage(totalSeconds, daysSoFar)),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = stringResource(R.string.analytics_goal_met),
            value = pluralStringResource(R.plurals.home_streak_days, goalMetDays, goalMetDays),
            modifier = Modifier.weight(1f)
        )
    }

    Card(shape = ShapeLargeCard) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SectionLabel(stringResource(R.string.analytics_heatmap_label))
                Text(
                    text = stringResource(R.string.analytics_heatmap_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZenithMuted
                )
            }
            MonthlyHeatmap(
                data = heatmapData,
                today = today,
                month = window.month,
                selectedDate = selectedDateStr,
                description = stringResource(R.string.analytics_heatmap_a11y, formatDuration(totalSeconds), activeDays),
                onDaySelect = { dateStr, _ -> selectedDateStr = if (selectedDateStr == dateStr) null else dateStr }
            )
            HeatmapLegend()
        }
    }

    selectedDateStr?.let { dateStr ->
        val best = heatmapData.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
        SelectedDayCard(
            title = runCatching { LocalDate.parse(dateStr).format(DAY_FORMAT) }.getOrDefault(dateStr),
            detail = dateDetailMap[dateStr],
            note = if (dateStr == best) stringResource(R.string.analytics_best_day_month) else null
        )
    }

    if (subjects.isNotEmpty()) SubjectBars(subjects, totalSeconds)
}

// "‹  December 2026  ›": steps through the months that have data, never past the current one.
@Composable
private fun MonthPicker(window: MonthWindow, onPrevious: () -> Unit, onNext: () -> Unit) {
    val locale = Locale.getDefault()
    val label = window.month.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MonthArrow(Icons.Rounded.ChevronLeft, stringResource(R.string.analytics_month_previous), window.canGoBack, onPrevious)
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = ZenithPlatinum,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
        MonthArrow(Icons.Rounded.ChevronRight, stringResource(R.string.analytics_month_next), window.canGoForward, onNext)
    }
}

@Composable
private fun MonthArrow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val haptics = rememberHaptics()
    IconButton(
        onClick = { haptics(ZenithHaptic.Tick); onClick() },
        enabled = enabled,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) ZenithPlatinum else ZenithMuted.copy(alpha = 0.4f)
        )
    }
}

// ── Shared pieces ─────────────────────────────────────────────────────────────

private val ShapeLargeCard = RoundedCornerShape(20.dp)

@Composable
private fun Card(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = ShapeMedium,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, shape)
    ) { content() }
}

@Composable
internal fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(ShapeMedium)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
    }
}

@Composable
internal fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
}

// "BY SUBJECT": a label row and a thin bar per subject, relative to the period total.
@Composable
internal fun SubjectBars(subjects: List<SubjectTotal>, totalSeconds: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionLabel(stringResource(R.string.analytics_by_subject))
        subjects.forEachIndexed { index, item ->
            // Each bar fills from empty, 80 ms after the one above it.
            val fraction = animatedFill(
                if (totalSeconds > 0) (item.seconds.toFloat() / totalSeconds).coerceIn(0f, 1f) else 0f,
                order = index
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(item.category, style = MaterialTheme.typography.bodyMedium, color = ZenithPlatinum)
                    Text(formatDuration(item.seconds), style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(ZenithSurfaceVar)) {
                    Box(Modifier.fillMaxWidth(fraction).height(6.dp).clip(RoundedCornerShape(3.dp)).background(ZenithPlatinum))
                }
            }
        }
    }
}

@Composable
private fun SelectedDayCard(title: String, detail: DayDetail?, note: String? = null) {
    Card(shape = ShapeMedium) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium), color = ZenithPlatinum)
                    val count = detail?.categories?.size ?: 0
                    Text(
                        text = if (count > 0) {
                            val subjectsText = pluralStringResource(R.plurals.analytics_subjects_studied, count, count)
                            if (note != null) "$subjectsText · $note" else subjectsText
                        } else stringResource(R.string.analytics_day_none),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZenithMuted
                    )
                }
                Text(
                    formatDuration(detail?.totalSeconds ?: 0),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Light),
                    color = ZenithPlatinum
                )
            }
            detail?.categories?.forEach { item ->
                val fraction = if (detail.totalSeconds > 0) item.seconds.toFloat() / detail.totalSeconds else 0f
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.category, style = MaterialTheme.typography.bodyMedium, color = ZenithSilver)
                        Text(
                            "${formatDuration(item.seconds)} (${(fraction * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = ZenithMuted
                        )
                    }
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(ZenithSurfaceVar)) {
                        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(RoundedCornerShape(2.dp)).background(ZenithPlatinum))
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapLegend() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(12.dp).border(2.dp, ZenithAmber, RoundedCornerShape(3.dp)))
            Text(stringResource(R.string.analytics_today_marker), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.analytics_less), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
            Spacer(Modifier.width(6.dp))
            listOf(0.0f, 0.30f, 0.55f, 0.80f, 1.0f).forEach { alpha ->
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (alpha == 0f) ZenithSurfaceVar else ZenithPlatinum.copy(alpha = alpha))
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.analytics_more), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
    }
}

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
