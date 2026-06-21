package com.example.zenith.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
    color: Color = Color.White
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
        TimerDigitPair(tens = hourTens, units = hourUnits, color = color)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f))

        // Minutes
        TimerDigitPair(tens = minTens, units = minUnits, color = color)

        // Separator
        TimerSeparator(color = color.copy(alpha = 0.4f))

        // Seconds
        TimerDigitPair(tens = secTens, units = secUnits, color = color)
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
    color: Color
) {
    Row {
        AnimatedDigit(digit = tens,  color = color)
        AnimatedDigit(digit = units, color = color)
    }
}

// Renders a single digit with a slide animation on change.
// When `digit` changes, the old value slides out upward
// and the new value slides in from below.
@Composable
private fun AnimatedDigit(
    digit: Int,
    color: Color
) {
    // AnimatedContent watches `digit` as its target state.
    // Whenever digit changes, it runs the transition defined in transitionSpec.
    AnimatedContent(
        targetState   = digit,
        transitionSpec = {

            // slideInVertically — new content enters from below (positive y = below)
            // initialOffsetY: the starting y offset as a fraction of full height
            // { fullHeight -> fullHeight } means start at +100% (fully below)
            val enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight }
            )

            // slideOutVertically — old content exits upward (negative y = above)
            // targetOffsetY: the final y offset
            // { fullHeight -> -fullHeight } means end at -100% (fully above)
            val exit = slideOutVertically(
                targetOffsetY = { fullHeight -> -fullHeight }
            )

            // togetherWith combines enter + exit into one ContentTransform
            enter togetherWith exit
        },
        label = "digit_$digit"
    ) { targetDigit ->

        // This Text renders inside AnimatedContent.
        // AnimatedContent handles the cross-fade between old and new.
        Text(
            text  = targetDigit.toString(),
            style = TextStyle(
                fontSize     = 72.sp,
                fontWeight   = FontWeight.Thin,  // luxury watch-face feel
                letterSpacing = 2.sp,
                color        = color
            )
        )
    }
}

// The colon separator between digit pairs
@Composable
private fun TimerSeparator(
    color: Color
) {
    Text(
        text  = ":",
        style = TextStyle(
            fontSize     = 72.sp,
            fontWeight   = FontWeight.Thin,
            color        = color
        )
    )
}