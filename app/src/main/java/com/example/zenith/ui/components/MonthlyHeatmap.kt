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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    today: LocalDate = LocalDate.now(),   // pass the live date so the "today" ring and future days stay right
    month: YearMonth = YearMonth.from(today), // the month shown
    modifier: Modifier = Modifier,
    description: String = "",
    selectedDate: String? = null,
    onDaySelect: (dateStr: String, seconds: Int) -> Unit = { _, _ -> }
) {
    val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    val yearMonth      = month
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
                .semantics { if (description.isNotEmpty()) contentDescription = description }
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
            val pxGap = 6.dp.toPx()
            val pxActualCell = pxCell - pxGap

            // Draw weekday headers (M T W T F S S)
            weekdayLabels.forEachIndexed { index, label ->
                val headerX = index * pxCell + pxCell / 2
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    headerX,
                    17.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = ZenithMuted.toArgb()
                        textSize = 12.sp.toPx()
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

                val corner = CornerRadius(8.dp.toPx())

                // Today: amber ring. Selected day: platinum ring (both can apply to one cell).
                if (date == today) {
                    drawRoundRect(
                        color        = ZenithAmber,
                        topLeft      = Offset(x - 2.dp.toPx(), y - 2.dp.toPx()),
                        size         = Size(pxActualCell + 4.dp.toPx(), pxActualCell + 4.dp.toPx()),
                        cornerRadius = CornerRadius(10.dp.toPx())
                    )
                    drawRoundRect(
                        color        = ZenithBlack,
                        topLeft      = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
                        size         = Size(pxActualCell + 2.dp.toPx(), pxActualCell + 2.dp.toPx()),
                        cornerRadius = CornerRadius(9.dp.toPx())
                    )
                }
                if (dateStr == selectedDate) {
                    drawRoundRect(
                        color        = ZenithPlatinum,
                        topLeft      = Offset(x - 3.dp.toPx(), y - 3.dp.toPx()),
                        size         = Size(pxActualCell + 6.dp.toPx(), pxActualCell + 6.dp.toPx()),
                        cornerRadius = CornerRadius(11.dp.toPx()),
                        style        = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())
                    )
                }

                drawRoundRect(
                    color        = cellColor,
                    topLeft      = Offset(x, y),
                    size         = Size(pxActualCell, pxActualCell),
                    cornerRadius = corner
                )

                // Day number: dark on the bright cells, silver elsewhere
                val bright = date <= today && seconds > 0 && intensity >= 0.6
                drawContext.canvas.nativeCanvas.drawText(
                    day.toString(),
                    x + pxActualCell / 2,
                    y + pxActualCell / 2 + 4.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = (if (bright) ZenithBlack else ZenithSilver).toArgb()
                        textSize = 12.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                    }
                )
            }
        }
    }
}