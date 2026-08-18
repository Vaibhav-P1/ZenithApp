package com.example.zenith.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// TimerDisplay — The premium digit clock at the heart of Zenith
// Fully responsive, normalized against system font scaling to prevent clipping
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun TimerDisplay(
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: Int = 68,
    fontWeight: FontWeight = FontWeight.Light
) {
    val density = LocalDensity.current
    // Normalize against system font scale setting (prevents clipping on devices with large font scaling)
    val scaledFontSize = (fontSize.toFloat() / density.fontScale).sp

    val hours   = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    val hourTens   = hours / 10
    val hourUnits  = hours % 10
    val minTens    = minutes / 10
    val minUnits   = minutes % 10
    val secTens    = seconds / 10
    val secUnits   = seconds % 10

    Row(
        modifier              = modifier,
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Hours
        TimerDigitPair(tens = hourTens, units = hourUnits, color = color, fontSize = scaledFontSize, fontWeight = fontWeight)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f), fontSize = scaledFontSize, fontWeight = fontWeight)

        // Minutes
        TimerDigitPair(tens = minTens, units = minUnits, color = color, fontSize = scaledFontSize, fontWeight = fontWeight)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f), fontSize = scaledFontSize, fontWeight = fontWeight)

        // Seconds
        TimerDigitPair(tens = secTens, units = secUnits, color = color, fontSize = scaledFontSize, fontWeight = fontWeight)
    }
}

@Composable
private fun TimerDigitPair(
    tens: Int,
    units: Int,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight
) {
    Row {
        AnimatedDigit(digit = tens,  color = color, fontSize = fontSize, fontWeight = fontWeight)
        AnimatedDigit(digit = units, color = color, fontSize = fontSize, fontWeight = fontWeight)
    }
}

@Composable
private fun AnimatedDigit(
    digit: Int,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight
) {
    AnimatedContent(
        targetState = digit,
        transitionSpec = {
            val enter = slideInVertically(
                animationSpec = tween(durationMillis = 300),
                initialOffsetY = { fullHeight -> (fullHeight * 0.3f).toInt() }
            ) + fadeIn(animationSpec = tween(durationMillis = 300))

            val exit = slideOutVertically(
                animationSpec = tween(durationMillis = 300),
                targetOffsetY = { fullHeight -> (-fullHeight * 0.3f).toInt() }
            ) + fadeOut(animationSpec = tween(durationMillis = 300))

            enter togetherWith exit
        },
        label = "digit_$digit"
    ) { targetDigit ->
        Text(
            text  = targetDigit.toString(),
            style = TextStyle(
                fontSize            = fontSize,
                fontWeight          = fontWeight,
                letterSpacing       = (-1).sp,
                color               = color,
                fontFamily          = FontFamily.Default,
                fontFeatureSettings = "tnum"
            )
        )
    }
}

@Composable
private fun TimerSeparator(
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight
) {
    Text(
        text  = ":",
        style = TextStyle(
            fontSize            = fontSize,
            fontWeight          = fontWeight,
            letterSpacing       = (-1).sp,
            color               = color,
            fontFamily          = FontFamily.Default,
            fontFeatureSettings = "tnum"
        ),
        modifier = Modifier.padding(bottom = 4.dp, start = 1.dp, end = 1.dp)
    )
}