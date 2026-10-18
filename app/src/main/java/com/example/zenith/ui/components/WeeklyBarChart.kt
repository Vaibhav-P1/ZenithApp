package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.zenith.R
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.DayData
import java.time.LocalDate
import java.util.Locale

// ─────────────────────────────────────────────────────────────────────────────
// WeeklyBarChart — seven bars, a dashed amber line for the daily goal, today in amber.
//
// The chart is drawn for sighted users and described as a whole for screen readers; the day
// labels underneath are real buttons (48 dp wide targets) that select a day for the detail card.
// ─────────────────────────────────────────────────────────────────────────────

private val ChartHeight = 150.dp

@Composable
fun WeeklyBarChart(
    data: List<DayData>,
    goalSeconds: Int,
    modifier: Modifier = Modifier,
    selectedDay: DayData? = null,
    onDaySelect: (DayData) -> Unit = {}
) {
    if (data.isEmpty()) return

    val scaleMax = maxOf(data.maxOf { it.seconds }, goalSeconds, 1)
    val goalFraction = goalSeconds.toFloat() / scaleMax
    val description = chartDescription(data, goalSeconds)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .semantics { contentDescription = description }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gap = 10.dp.toPx()
                val barWidth = (size.width - gap * (data.size - 1)) / data.size
                val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                data.forEachIndexed { index, day ->
                    val x = index * (barWidth + gap)
                    val ratio = day.seconds.toFloat() / scaleMax
                    val barHeight = (size.height * ratio).coerceAtLeast(if (day.seconds > 0) 6.dp.toPx() else 3.dp.toPx())
                    val color = when {
                        day.isToday -> ZenithAmber
                        day.seconds > 0 -> ZenithPlatinum.copy(alpha = if (day.dateStr == selectedDay?.dateStr) 1f else 0.55f)
                        else -> ZenithBorderSubtle
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )
                }

                if (goalSeconds > 0) {
                    val y = size.height * (1f - goalFraction)
                    drawLine(
                        color = ZenithAmber.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                    )
                }
            }

            if (goalSeconds > 0) {
                Text(
                    text = stringResource(R.string.analytics_goal_label, formatShort(goalSeconds)),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZenithAmber,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(y = ChartHeight * (1f - goalFraction) - 20.dp)
                )
            }
        }

        // Day labels double as the tap targets.
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            data.forEach { day ->
                val isSelected = day.dateStr == selectedDay?.dateStr
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = ZenithSpacing.minTouchTarget)
                        .clickable(role = Role.Button) { onDaySelect(day) }
                        .semantics {
                            contentDescription = dayName(day, long = true)
                            selected = isSelected
                        }
                ) {
                    Text(
                        text = dayName(day, long = false),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (day.isToday || isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = when {
                            day.isToday -> ZenithAmber
                            isSelected -> ZenithPlatinum
                            else -> ZenithMuted
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.clearAndSetSemantics { }
                    )
                }
            }
        }
    }
}

@Composable
private fun chartDescription(data: List<DayData>, goalSeconds: Int): String {
    val days = data.map { "${dayName(it, long = true)} ${formatSpoken(it.seconds)}" }.joinToString(". ")
    return stringResource(R.string.analytics_chart_a11y, days, formatSpoken(goalSeconds))
}

private fun dayName(day: DayData, long: Boolean): String {
    val date = runCatching { LocalDate.parse(day.dateStr) }.getOrNull() ?: return day.label
    val style = if (long) java.time.format.TextStyle.FULL else java.time.format.TextStyle.SHORT
    return date.dayOfWeek.getDisplayName(style, Locale.getDefault())
}

private fun formatShort(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 && m > 0 -> "${h}h ${m}m"
        h > 0 -> "${h}h"
        else -> "${m}m"
    }
}

@Composable
private fun formatSpoken(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> stringResource(R.string.analytics_spoken_hm, h, m)
        else -> stringResource(R.string.analytics_spoken_m, m)
    }
}
