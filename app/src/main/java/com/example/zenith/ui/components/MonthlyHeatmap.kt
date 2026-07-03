package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// MonthlyHeatmap — GitHub contribution style calendar
//
// Draws a grid of cells, one per day of the current month.
// Cell color intensity = how many seconds studied that day.
//
// What you'll learn:
//   • YearMonth — Java time API for month calculations
//   • Mapping data intensity to color alpha
//   • Grid layout math on Canvas (row/col → pixel position)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MonthlyHeatmap(
    data: Map<String, Int>,         // date string → seconds
    modifier: Modifier = Modifier
) {
    val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val today          = LocalDate.now()
    val yearMonth      = YearMonth.of(today.year, today.month)
    val daysInMonth    = yearMonth.lengthOfMonth()

    // Max seconds in any day this month — used to scale intensity
    val maxSeconds = data.values.maxOrNull()?.coerceAtLeast(1) ?: 1

    // Grid: 7 columns (days of week), rows as needed
    val cols = 7

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        val canvasWidth = size.width
        val cellSize    = (canvasWidth / (cols + 0.5f))
        val gap         = cellSize * 0.15f
        val actualCell  = cellSize - gap

        // Find what day of week the 1st falls on (1=Mon, 7=Sun)
        val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value - 1  // 0-indexed

        (1..daysInMonth).forEach { day ->
            val date    = yearMonth.atDay(day)
            val dateStr = date.format(dateFormatter)

            // Position in grid accounting for starting offset
            val position = day - 1 + firstDayOfWeek
            val col      = position % cols
            val row      = position / cols

            val x = col * cellSize + gap / 2
            val y = row * cellSize + gap / 2

            // Get seconds for this day
            val seconds = data[dateStr] ?: 0

            // Map seconds to color intensity
            val intensity = seconds.toFloat() / maxSeconds

            val cellColor = when {
                date > today    -> ZenithBorderSubtle           // future days
                seconds == 0    -> ZenithSurfaceVar             // studied nothing
                intensity < 0.3 -> ZenithPlatinum.copy(alpha = 0.25f)
                intensity < 0.6 -> ZenithPlatinum.copy(alpha = 0.50f)
                intensity < 0.8 -> ZenithPlatinum.copy(alpha = 0.75f)
                else            -> ZenithPlatinum               // peak day
            }

            // Highlight today with a border
            if (date == today) {
                drawRoundRect(
                    color        = ZenithBorderStrong,
                    topLeft      = Offset(x - 1.5f, y - 1.5f),
                    size         = Size(actualCell + 3f, actualCell + 3f),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }

            drawRoundRect(
                color        = cellColor,
                topLeft      = Offset(x, y),
                size         = Size(actualCell, actualCell),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }
    }
}