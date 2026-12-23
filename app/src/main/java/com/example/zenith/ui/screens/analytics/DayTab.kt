package com.example.zenith.ui.screens.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import androidx.compose.ui.layout.Layout
import com.example.zenith.domain.stats.ChartPlacement
import com.example.zenith.domain.stats.DayReport
import com.example.zenith.domain.stats.DayTimeline
import com.example.zenith.domain.stats.StripDay
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.formatDuration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// ─────────────────────────────────────────────────────────────────────────────
// The Day tab: a seven-day strip, the day's total with a change chip, the goal card, a bar of
// where the sessions fall in the day, three small stats, subjects and the session list.
// Stateless: AnalyticsScreen supplies the data and handles the selection.
// ─────────────────────────────────────────────────────────────────────────────

private val CLOCK: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val HERO_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
private val STRIP_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.getDefault())

@Composable
internal fun DayTab(
    report: DayReport,
    strip: List<StripDay>,
    today: LocalDate,
    nowMillis: Long,
    zone: ZoneId,
    onSelect: (LocalDate) -> Unit
) {
    val isToday = report.date == today

    DayStrip(strip = strip, selected = report.date, today = today, onSelect = onSelect)

    Hero(
        label = if (isToday) stringResource(R.string.analytics_hero_today) else report.date.format(HERO_DATE).uppercase(),
        seconds = report.totalSeconds
    ) {
        DeltaChip(report.totalSeconds, report.previousDaySeconds) { amount ->
            stringResource(if (isToday) R.string.analytics_vs_yesterday else R.string.analytics_vs_previous_day, amount)
        }
    }

    if (report.goalSeconds > 0) GoalCard(report)

    if (report.sessions.isNotEmpty()) DayBar(report, showNow = isToday, nowMillis = nowMillis, zone = zone)

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StatCard(stringResource(R.string.analytics_sessions), report.sessions.size.toString(), Modifier.weight(1f))
        StatCard(stringResource(R.string.analytics_avg_short), formatDuration(report.averageSeconds), Modifier.weight(1f))
        StatCard(stringResource(R.string.analytics_longest), formatDuration(report.longestSeconds), Modifier.weight(1f))
    }

    if (report.subjects.isNotEmpty()) SubjectBars(report.subjects, report.totalSeconds)

    SectionLabel(stringResource(if (isToday) R.string.analytics_todays_sessions else R.string.analytics_sessions_header))
    if (report.sessions.isEmpty()) {
        Text(
            text = stringResource(if (isToday) R.string.analytics_no_sessions_today else R.string.analytics_no_sessions_day),
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithMuted,
            modifier = Modifier.padding(vertical = 8.dp)
        )
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            report.sessions.forEach { SessionRow(it, zone) }
        }
    }
}

// ── The last seven days; a green dot means that day met the goal ─────────────

@Composable
private fun DayStrip(strip: List<StripDay>, selected: LocalDate, today: LocalDate, onSelect: (LocalDate) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().selectableGroup()
    ) {
        strip.forEach { day ->
            val isSelected = day.date == selected
            val name = if (day.date == today) stringResource(R.string.analytics_today_marker) else day.date.format(STRIP_DAY)
            val description = stringResource(
                if (day.goalMet) R.string.analytics_strip_met else R.string.analytics_strip_not_met,
                "$name ${day.date.dayOfMonth}"
            )
            val textColor = if (isSelected) ZenithBlack else ZenithPlatinum
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                modifier = Modifier
                    .weight(1f)
                    // Grows with a bigger font or display size instead of cutting the text off.
                    .heightIn(min = 64.dp)
                    .clip(ShapeMedium)
                    .background(if (isSelected) ZenithPlatinum else ZenithSurfaceVar)
                    .then(if (isSelected) Modifier else Modifier.border(1.dp, ZenithBorderSubtle, ShapeMedium))
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(day.date) })
                    .semantics { contentDescription = description }
                    .padding(vertical = 6.dp)
            ) {
                Text(
                    name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = textColor.copy(alpha = if (isSelected) 1f else 0.75f),
                    maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                Text(
                    day.date.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Light),
                    color = textColor,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .then(
                            if (day.goalMet) Modifier.background(ZenithEmerald)
                            else Modifier.border(1.5.dp, if (isSelected) ZenithBlack else ZenithMuted, CircleShape)
                        )
                )
            }
        }
    }
}

// ── Goal card ────────────────────────────────────────────────────────────────

@Composable
private fun GoalCard(report: DayReport) {
    val met = report.goalMet
    val shape = ShapeLarge
    val description = stringResource(R.string.goal_strip_a11y, report.totalSeconds / 60, report.goalSeconds / 60)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZenithSurfaceVar)
            .border(1.dp, if (met) ZenithEmerald.copy(alpha = 0.35f) else ZenithBorderSubtle, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.analytics_goal_title, report.goalSeconds / 60),
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver
            )
            if (met) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = ZenithEmerald, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (report.overGoalSeconds > 0) stringResource(R.string.analytics_goal_met_over, formatDuration(report.overGoalSeconds))
                        else stringResource(R.string.analytics_goal_met),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = ZenithEmerald
                    )
                }
            } else {
                Text(
                    stringResource(R.string.analytics_goal_to_go, formatDuration(report.remainingSeconds)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ZenithAmber
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x12FFFFFF))
                .semantics { contentDescription = description }
        ) {
            val fraction = com.example.zenith.ui.components.animatedFill(
                (report.totalSeconds.toFloat() / report.goalSeconds).coerceIn(0f, 1f)
            )
            Box(Modifier.fillMaxHeight().fillMaxWidth(fraction).background(if (met) ZenithEmerald else ZenithAmber))
        }
    }
}

// ── "Your day": each session as a block on a 00:00-24:00 bar ─────────────────

@Composable
private fun DayBar(report: DayReport, showNow: Boolean, nowMillis: Long, zone: ZoneId) {
    val blocks = DayTimeline.blocks(report.sessions, zone)
    val first = report.sessions.last().startTime
    val last = report.sessions.first().startTime
    val caption = stringResource(R.string.analytics_first_last, clock(first, zone), clock(last, zone))
    val description = stringResource(R.string.analytics_timeline_a11y, report.sessions.size, caption)

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeLarge)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeLarge)
            .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
            .semantics(mergeDescendants = false) { contentDescription = description }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            SectionLabel(stringResource(R.string.analytics_your_day))
            if (showNow) {
                Text(
                    stringResource(R.string.analytics_now_at, clock(nowMillis, zone)),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZenithAmber
                )
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            val bar = maxWidth
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(10.dp)).background(ZenithSurfaceVar)) {
                    blocks.forEach { b ->
                        // Short sessions get a minimum width; a block near midnight is kept inside the bar.
                        val width = (bar * b.widthFraction).coerceAtLeast(8.dp)
                        val x = ChartPlacement.keepInside((bar * b.startFraction).value, width.value, bar.value).dp
                        Box(
                            Modifier
                                .offset(x = x, y = 6.dp)
                                .width(width)
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ZenithPlatinum)
                        )
                    }
                    if (showNow) {
                        val markerWidth = 2.dp
                        val x = ChartPlacement.keepInside(
                            (bar * DayTimeline.fractionAt(nowMillis, zone)).value, markerWidth.value, bar.value
                        ).dp
                        Box(
                            Modifier
                                .offset(x = x)
                                .width(markerWidth)
                                .fillMaxHeight()
                                .background(ZenithAmber)
                        )
                    }
                }
                HourLabels()
            }
        }
        Text(
            caption,
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithSilver,
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics {},
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/**
 * The hour labels under the day bar. Each label is measured and centred on its hour, then kept
 * inside the bar, so it lines up the same with any font or display size.
 */
@Composable
private fun HourLabels() {
    Layout(
        content = {
            DayTimeline.HOUR_MARKS.forEach { hour ->
                Text(hour.toString(), style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
            }
        },
        modifier = Modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val width = constraints.maxWidth
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            placeables.forEachIndexed { i, p ->
                val centre = width * DayTimeline.markFraction(DayTimeline.HOUR_MARKS[i])
                val x = ChartPlacement.centredOn(centre, p.width.toFloat(), width.toFloat())
                p.place(x.roundToInt(), 0)
            }
        }
    }
}

// ── One session ──────────────────────────────────────────────────────────────

@Composable
private fun SessionRow(session: com.example.zenith.data.local.entity.StudySession, zone: ZoneId) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(ShapeMedium)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(horizontal = 16.dp)
    ) {
        Text(
            clock(session.startTime, zone),
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithSilver,
            modifier = Modifier.width(48.dp)
        )
        Text(
            session.category,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = ZenithPlatinum,
            modifier = Modifier.weight(1f)
        )
        if (session.note.isNotBlank()) {
            Icon(
                Icons.Rounded.EditNote,
                contentDescription = stringResource(R.string.analytics_has_note),
                tint = ZenithMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            formatDuration(session.durationSeconds),
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Light),
            color = ZenithPlatinum
        )
    }
}

private fun clock(epochMs: Long, zone: ZoneId): String = Instant.ofEpochMilli(epochMs).atZone(zone).format(CLOCK)
