package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// ─────────────────────────────────────────────────────────────────────────────
// MonthlyHeatmap — Dynamic grid height calculation with weekday headers
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MonthlyHeatmap(
    data: Map<String, Int>,         // date string → seconds
    today: LocalDate = LocalDate.now(),   // the month shown; pass the live date so it rolls over
    modifier: Modifier = Modifier,
    onDaySelect: (dateStr: String, seconds: Int) -> Unit = { _, _ -> }
) {
    val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val yearMonth      = YearMonth.of(today.year, today.month)
    val daysInMonth    = yearMonth.lengthOfMonth()

    val maxSeconds = data.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val cols = 7
    val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value - 1
    val totalGridCells = daysInMonth + firstDayOfWeek
    val numRows = kotlin.math.ceil(totalGridCells / 7.0).toInt()

    val weekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidth = maxWidth
        val cellSize = availableWidth / cols
        val topHeaderPadding = 24.dp

        // Dynamic total height calculation ensures NO bottom row clipping!
        val totalCanvasHeight = topHeaderPadding + (cellSize * numRows)

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalCanvasHeight)
                .pointerInput(data) {
                    detectTapGestures { tapOffset ->
                        val pxCellSize = size.width / cols
                        val headerOffsetPx = 24.dp.toPx()

                        if (tapOffset.y > headerOffsetPx) {
                            val col = (tapOffset.x / pxCellSize).toInt().coerceIn(0, 6)
                            val row = ((tapOffset.y - headerOffsetPx) / pxCellSize).toInt().coerceAtLeast(0)
                            val position = row * cols + col
                            val dayNumber = position - firstDayOfWeek + 1

                            if (dayNumber in 1..daysInMonth) {
                                val date = yearMonth.atDay(dayNumber)
                                val dateStr = date.format(dateFormatter)
                                onDaySelect(dateStr, data[dateStr] ?: 0)
                            }
                        }
                    }
                }
        ) {
            val canvasWidth = size.width
            val pxCell = canvasWidth / cols
            val pxGap = pxCell * 0.16f
            val pxActualCell = pxCell - pxGap

            // Draw weekday headers (M T W T F S S)
            weekdayLabels.forEachIndexed { index, label ->
                val headerX = index * pxCell + pxCell / 2
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    headerX,
                    14.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = android.graphics.Color.parseColor("#6A6A7A")
                        textSize = 10.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                    }
                )
            }

            val pxHeaderOffset = 24.dp.toPx()

            (1..daysInMonth).forEach { day ->
                val date = yearMonth.atDay(day)
                val dateStr = date.format(dateFormatter)

                val position = day - 1 + firstDayOfWeek
                val col = position % cols
                val row = position / cols

                val x = col * pxCell + pxGap / 2
                val y = pxHeaderOffset + row * pxCell + pxGap / 2

                val seconds = data[dateStr] ?: 0
                val intensity = seconds.toFloat() / maxSeconds

                val cellColor = when {
                    date > today    -> ZenithBorderSubtle
                    seconds == 0    -> ZenithSurfaceVar
                    intensity < 0.3 -> ZenithPlatinum.copy(alpha = 0.30f)
                    intensity < 0.6 -> ZenithPlatinum.copy(alpha = 0.55f)
                    intensity < 0.8 -> ZenithPlatinum.copy(alpha = 0.80f)
                    else            -> ZenithPlatinum
                }

                // Highlight today with border
                if (date == today) {
                    drawRoundRect(
                        color        = ZenithAmber,
                        topLeft      = Offset(x - 1.5f, y - 1.5f),
                        size         = Size(pxActualCell + 3f, pxActualCell + 3f),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }

                drawRoundRect(
                    color        = cellColor,
                    topLeft      = Offset(x, y),
                    size         = Size(pxActualCell, pxActualCell),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )
            }
        }
    }
}