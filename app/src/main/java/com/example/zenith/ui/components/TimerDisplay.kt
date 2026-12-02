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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.example.zenith.R
import com.example.zenith.ui.theme.LocalMotionPolicy
import com.example.zenith.ui.theme.MotionPolicy
import com.example.zenith.ui.theme.ZenithBodyFontFamily
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// TimerDisplay — The premium digit clock at the heart of Zenith
// Fully responsive, normalized against system font scaling to prevent clipping
// ─────────────────────────────────────────────────────────────────────────────

private const val MAX_TIMER_FONT_SCALE = 1.15f

// "1 hour 2 minutes 3 seconds" for screen readers; hours are left out when zero.
@Composable
fun timerSpokenText(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    val parts = buildList {
        if (h > 0) add(pluralStringResource(R.plurals.timer_hours, h, h))
        add(pluralStringResource(R.plurals.timer_minutes, m, m))
        add(pluralStringResource(R.plurals.timer_seconds, s, s))
    }
    return parts.joinToString(" ")
}

@Composable
fun TimerDisplay(
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: Int = 68,
    fontWeight: FontWeight = FontWeight.Light,
    paused: Boolean = false
) {
    val density = LocalDensity.current
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    // A paused timer blinks gently (1.2 s) so it is obvious at a glance; the label says so too.
    val blink = if (paused && !reduced) {
        rememberInfiniteTransition(label = "pausedBlink").animateFloat(
            initialValue = 1f, targetValue = 1f,
            animationSpec = infiniteRepeatable(keyframes {
                durationMillis = 1200
                1f at 0; 1f at 599; 0.35f at 600; 0.35f at 1199
            }),
            label = "pausedAlpha"
        ).value
    } else 1f
    // Follow the user's font scale, but only up to 1.15x so 00:00:00 never clips.
    val fontScale = density.fontScale
    val scaledFontSize = (fontSize.toFloat() * minOf(fontScale, MAX_TIMER_FONT_SCALE) / fontScale).sp

    val hours   = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    val hourTens   = hours / 10
    val hourUnits  = hours % 10
    val minTens    = minutes / 10
    val minUnits   = minutes % 10
    val secTens    = seconds / 10
    val secUnits   = seconds % 10

    val spoken = timerSpokenText(totalSeconds)

    Row(
        modifier              = modifier
            .alpha(blink)
            .clearAndSetSemantics { contentDescription = spoken },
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
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    AnimatedContent(
        targetState = digit,
        transitionSpec = {
            if (reduced) return@AnimatedContent EnterTransition.None togetherWith ExitTransition.None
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
                fontFamily          = ZenithBodyFontFamily,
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
            fontFamily          = ZenithBodyFontFamily,
            fontFeatureSettings = "tnum"
        ),
        modifier = Modifier.padding(bottom = 4.dp, start = 1.dp, end = 1.dp)
    )
}