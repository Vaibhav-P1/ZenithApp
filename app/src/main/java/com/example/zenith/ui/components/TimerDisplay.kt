package com.example.zenith.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ─────────────────────────────────────────────────────────────────────────────
// TimerDisplay — The premium digit clock at the heart of Zenith
//
// Renders HH:MM:SS where each digit animates independently.
// When a digit changes, the old one slides up and out while
// the new one slides up and in — like a split-flap airport board.
//
// What you'll learn here:
//   • AnimatedContent — animates between two composable states
//   • slideInVertically / slideOutVertically — directional slide transitions
//   • togetherWith — combines enter + exit into one ContentTransform
//   • Breaking UI into tiny single-responsibility composables
//     (TimerDisplay → TimerDigitPair → AnimatedDigit)
// ─────────────────────────────────────────────────────────────────────────────

// ── Public composable ─────────────────────────────────────────────────────────

// totalSeconds — the raw seconds count from your ViewModel.
// TimerDisplay converts it to HH:MM:SS and renders each digit.
//
// Example: 8072 seconds → 02:14:32
//   hours   = 8072 / 3600 = 2
//   minutes = (8072 % 3600) / 60 = 14
//   seconds = 8072 % 60 = 32

@Composable
fun TimerDisplay(
    totalSeconds: Int,
    modifier: Modifier = Modifier,
    color: Color = Color.White,
    fontSize: Int = 86          // ← new parameter with default
) {
    // ── Time math ─────────────────────────────────────────────────────────
    val hours   = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60

    // Each unit is split into tens digit + units digit
    // Example: 34 minutes → tens = 3, units = 4
    val hourTens   = hours / 10
    val hourUnits  = hours % 10
    val minTens    = minutes / 10
    val minUnits   = minutes % 10
    val secTens    = seconds / 10
    val secUnits   = seconds % 10

    // ── Layout ────────────────────────────────────────────────────────────
    // Row of: [HH] [:] [MM] [:] [SS]
    Row(
        modifier            = modifier,
        verticalAlignment   = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {

        // Hours
        TimerDigitPair(tens = hourTens, units = hourUnits, color = color,fontSize = fontSize)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f),fontSize = fontSize)

        // Minutes
        TimerDigitPair(tens = minTens, units = minUnits, color = color,fontSize = fontSize)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f),fontSize = fontSize)

        // Seconds
        TimerDigitPair(tens = secTens, units = secUnits, color = color,fontSize = fontSize)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PRIVATE COMPOSABLES
// Each composable below does exactly one thing.
// This is the single-responsibility principle applied to UI.
// ─────────────────────────────────────────────────────────────────────────────

// Renders one two-digit group — e.g. "14" for minutes
@Composable
private fun TimerDigitPair(
    tens: Int,
    units: Int,
    color: Color,
    fontSize: Int
) {
    Row {
        AnimatedDigit(digit = tens,  color = color, fontSize = fontSize)
        AnimatedDigit(digit = units, color = color, fontSize = fontSize)
    }
}

// Renders a single digit with a slide animation on change.
// When `digit` changes, the old value slides out upward
// and the new value slides in from below.
// Renders a single digit with a slide animation on change.
@Composable
private fun AnimatedDigit(
    digit: Int,
    color: Color,
    fontSize: Int
) {
    AnimatedContent(
        targetState = digit,
        transitionSpec = {
            val enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight }
            )
            val exit = slideOutVertically(
                targetOffsetY = { fullHeight -> -fullHeight }
            )
            enter togetherWith exit
        },
        label = "digit_$digit"
    ) { targetDigit ->
        Text(
            text  = targetDigit.toString(),
            style = TextStyle(
                fontSize      = fontSize.sp,    // ← uses passed-in size
                fontWeight    = FontWeight.Thin,
                letterSpacing = (-2).sp,      // ← tighter spacing, digits closer
                color         = color
            )
        )
    }
}

// The colon separator between digit pairs
@Composable
private fun TimerSeparator(
    color: Color,
    fontSize: Int
) {
    Text(
        text  = ":",
        style = TextStyle(
            fontSize      = fontSize.sp,            // ← match digit size
            fontWeight    = FontWeight.Thin,
            letterSpacing = (-2).sp,
            color         = color
        ),
        modifier = Modifier.padding(bottom = 8.dp) // colon sits slightly high, nudge down
    )
}