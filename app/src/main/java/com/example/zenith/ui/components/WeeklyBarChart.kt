package com.example.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.DayData

// ─────────────────────────────────────────────────────────────────────────────
// WeeklyBarChart — Canvas drawn bar chart for Mon–Sun
//
// What you'll learn:
//   • drawRoundRect — rounded rectangle on Canvas
//   • Scaling values to pixel height — key chart math
//   • Drawing text on Canvas with nativeCanvas
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun WeeklyBarChart(
    data: List<DayData>,
    modifier: Modifier = Modifier
) {
    if (data.isEmpty()) return

    val maxSeconds = data.maxOf { it.seconds }.coerceAtLeast(1)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        val canvasWidth  = size.width
        val canvasHeight = size.height

        val barCount     = data.size
        val totalSpacing = canvasWidth * 0.4f
        val barWidth     = (canvasWidth - totalSpacing) / barCount
        val spacing      = totalSpacing / (barCount + 1)

        // Reserve bottom 28px for day labels
        val chartHeight  = canvasHeight - 28.dp.toPx()

        data.forEachIndexed { index, day ->

            val x = spacing + index * (barWidth + spacing)

            // Scale bar height to available chart height
            val heightRatio = day.seconds.toFloat() / maxSeconds
            val barHeight   = (chartHeight * heightRatio).coerceAtLeast(
                if (day.seconds > 0) 8.dp.toPx() else 0f
            )
            val y = chartHeight - barHeight

            // Bar color — today gets platinum, others get muted
            val barColor = when {
                day.isToday && day.seconds > 0 -> ZenithPlatinum
                day.isToday                    -> ZenithBorderMid
                day.seconds > 0                -> ZenithSilver.copy(alpha = 0.5f)
                else                           -> ZenithBorderSubtle
            }

            // Draw bar
            drawRoundRect(
                color       = barColor,
                topLeft     = Offset(x, y),
                size        = Size(barWidth, barHeight.coerceAtLeast(4.dp.toPx())),
                cornerRadius = CornerRadius(4.dp.toPx())
            )

            // Draw day label below bar
            drawContext.canvas.nativeCanvas.drawText(
                day.label,
                x + barWidth / 2,
                canvasHeight,
                android.graphics.Paint().apply {
                    color     = if (day.isToday)
                        android.graphics.Color.parseColor("#E8E8F0")
                    else
                        android.graphics.Color.parseColor("#7A7A8A")
                    textSize  = 10.dp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                    isAntiAlias = true
                }
            )
        }
    }
}