package com.example.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics
import kotlinx.coroutines.launch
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.zenith.R
import com.example.zenith.domain.stats.ChartPlacement
import com.example.zenith.domain.stats.ChartScale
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
    val haptics = rememberHaptics()

    // Bars grow from zero 50 ms apart on first show, and glide to new heights when the data changes.
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val ratios = data.map { it.seconds.toFloat() / scaleMax }
    val animated = remember(data.size) { List(data.size) { Animatable(0f) } }
    LaunchedEffect(ratios) {
        animated.forEachIndexed { i, bar ->
            launch {
                if (reduced) bar.snapTo(ratios[i])
                else bar.animateTo(ratios[i], tween(ZenithMotion.DATA, delayMillis = i * 50, easing = ZenithMotion.Emphasized))
            }
        }
    }

    // The goal label is measured (its size depends on the phone's font and display size) and the
    // top of the chart is kept free for it, so it never ends up outside the card.
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.bodySmall.copy(color = ZenithAmber)
    val goalText = if (goalSeconds > 0) stringResource(R.string.analytics_goal_label, formatShort(goalSeconds)) else null
    val goalLabel = remember(goalText, labelStyle, measurer) { goalText?.let { measurer.measure(it, labelStyle) } }
    val density = LocalDensity.current

    Column(modifier = modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(ChartHeight)
                .semantics { contentDescription = description }
        ) {
            val gapDp = 10.dp
            val barWidthDp = (maxWidth - gapDp * (data.size - 1)) / data.size
            val scale = with(density) {
                ChartScale(
                    height = ChartHeight.toPx(),
                    labelHeight = goalLabel?.size?.height?.toFloat() ?: 0f,
                    labelGap = if (goalLabel != null) 4.dp.toPx() else 0f
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    // Tapping a bar selects its day, like tapping the label under it.
                    .pointerInput(data) {
                        detectTapGestures { tap ->
                            val gap = gapDp.toPx()
                            val barWidth = (size.width - gap * (data.size - 1)) / data.size
                            val index = (tap.x / (barWidth + gap)).toInt().coerceIn(0, data.lastIndex)
                            haptics(ZenithHaptic.Tick)
                            onDaySelect(data[index])
                        }
                    }
            ) {
                val gap = gapDp.toPx()
                val barWidth = (size.width - gap * (data.size - 1)) / data.size
                val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())

                data.forEachIndexed { index, day ->
                    val x = index * (barWidth + gap)
                    val ratio = animated.getOrNull(index)?.value ?: 0f
                    val barHeight = (size.height - scale.yFor(ratio)).coerceAtLeast(if (day.seconds > 0) 6.dp.toPx() else 3.dp.toPx())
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

                if (goalLabel != null) {
                    val y = scale.yFor(goalFraction)
                    drawLine(
                        color = ZenithAmber.copy(alpha = 0.55f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                    )
                    drawText(
                        goalLabel,
                        topLeft = Offset(
                            ChartPlacement.keepInside(size.width - goalLabel.size.width, goalLabel.size.width.toFloat(), size.width),
                            scale.labelTopAbove(y)
                        )
                    )
                }
            }

            // The selected bar's value pops up above it.
            val selectedIndex = data.indexOfFirst { it.dateStr == selectedDay?.dateStr }
            if (selectedIndex >= 0 && data[selectedIndex].seconds > 0) {
                val barTop = ChartHeight - with(density) { scale.yFor(animated.getOrNull(selectedIndex)?.value ?: 0f).toDp() }
                val pop = remember(selectedIndex) { Animatable(if (reduced) 1f else 0.85f) }
                LaunchedEffect(selectedIndex) { pop.animateTo(1f, ZenithMotion.springSoft()) }
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .offset(
                            x = (barWidthDp + gapDp) * selectedIndex + barWidthDp / 2 - 36.dp,
                            y = ChartHeight - barTop - 36.dp
                        )
                        .width(72.dp)
                        .height(30.dp)
                        .graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value }
                        .clearAndSetSemantics { }
                ) {
                    Text(
                        text = formatShort(data[selectedIndex].seconds),
                        style = MaterialTheme.typography.labelLarge,
                        color = ZenithPlatinum,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(ShapeSmall)
                            .background(ZenithContainerHigh)
                            .border(1.dp, ZenithBorderMid, ShapeSmall)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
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
                        .clickable(role = Role.Button) {
                            if (!isSelected) haptics(ZenithHaptic.Tick)
                            onDaySelect(day)
                        }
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
