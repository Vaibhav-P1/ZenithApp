package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.DayData

// ─────────────────────────────────────────────────────────────────────────────
// WeeklyBarChart — Interactive, Canvas-drawn bar chart with duration labels
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun WeeklyBarChart(
    data: List<DayData>,
    modifier: Modifier = Modifier,
    selectedDay: DayData? = null,
    onDaySelect: (DayData) -> Unit = {}
) {
    if (data.isEmpty()) return

    val maxSeconds = data.maxOf { it.seconds }.coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .pointerInput(data) {
                detectTapGestures { tapOffset ->
                    val canvasWidth = size.width
                    val barCount = data.size
                    val totalSpacing = canvasWidth * 0.35f
                    val barWidth = (canvasWidth - totalSpacing) / barCount
                    val spacing = totalSpacing / (barCount + 1)

                    data.forEachIndexed { index, day ->
                        val xStart = spacing + index * (barWidth + spacing)
                        val xEnd = xStart + barWidth
                        if (tapOffset.x in xStart..xEnd) {
                            onDaySelect(day)
                        }
                    }
                }
            }
    ) {
        val canvasWidth  = size.width
        val canvasHeight = size.height

        val barCount     = data.size
        val totalSpacing = canvasWidth * 0.35f
        val barWidth     = (canvasWidth - totalSpacing) / barCount
        val spacing      = totalSpacing / (barCount + 1)

        // Top 24px for duration text, bottom 24px for day labels
        val topPadding   = 24.dp.toPx()
        val bottomPadding = 24.dp.toPx()
        val chartHeight  = canvasHeight - topPadding - bottomPadding

        data.forEachIndexed { index, day ->
            val isSelected = selectedDay?.dateStr == day.dateStr

            val x = spacing + index * (barWidth + spacing)

            // Scale bar height to available chart height
            val heightRatio = day.seconds.toFloat() / maxSeconds
            val barHeight   = (chartHeight * heightRatio).coerceAtLeast(
                if (day.seconds > 0) 10.dp.toPx() else 4.dp.toPx()
            )
            val y = topPadding + (chartHeight - barHeight)

            // Bar color
            val barColor = when {
                isSelected                     -> ZenithPlatinum
                day.isToday && day.seconds > 0 -> ZenithPlatinum.copy(alpha = 0.9f)
                day.seconds > 0                -> ZenithSilver.copy(alpha = 0.55f)
                else                           -> ZenithBorderSubtle
            }

            // Draw bar
            drawRoundRect(
                color        = barColor,
                topLeft      = Offset(x, y),
                size         = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(6.dp.toPx())
            )

            // Duration text above bar (if > 0)
            if (day.seconds > 0) {
                val labelText = formatCompactSeconds(day.seconds)
                drawContext.canvas.nativeCanvas.drawText(
                    labelText,
                    x + barWidth / 2,
                    y - 6.dp.toPx(),
                    android.graphics.Paint().apply {
                        color = if (isSelected || day.isToday)
                            android.graphics.Color.parseColor("#FFFFFF")
                        else
                            android.graphics.Color.parseColor("#9A9AB0")
                        textSize = 10.dp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isAntiAlias = true
                    }
                )
            }

            // Day label below bar
            drawContext.canvas.nativeCanvas.drawText(
                day.label,
                x + barWidth / 2,
                canvasHeight - 4.dp.toPx(),
                android.graphics.Paint().apply {
                    color = if (isSelected || day.isToday)
                        android.graphics.Color.parseColor("#E8E8F0")
                    else
                        android.graphics.Color.parseColor("#6A6A7A")
                    textSize = 11.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }
            )
        }
    }
}

private fun formatCompactSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}h${if (m > 0) "${m}m" else ""}"
        m > 0 -> "${m}m"
        else  -> "<1m"
    }
}