package com.example.zenith.ui.screens.home

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.components.TimerAura
import com.example.zenith.ui.components.TimerDisplay
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum

// ─────────────────────────────────────────────────────────────────────────────
// FocusScreen — Immersive full-screen timer experience
//
// Design intent:
//   Pure black. Nothing but the timer and its aura.
//   The outside world disappears. Only the work exists.
//
// Technical highlights:
//   • Screen orientation lock — forces landscape programmatically
//   • DisposableEffect — runs setup code and cleanup when composable leaves
//   • animateFloatAsState — smooth fade in of the hint text
//   • Clickable with no ripple — tap anywhere to exit, no visual noise
//
// What you'll learn:
//   • DisposableEffect — how to run side effects with cleanup in Compose
//   • findActivity() — walking the Context chain to get the Activity
//   • requestedOrientation — locking screen rotation programmatically
//   • Why we restore orientation in the onDispose block
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FocusScreen(
    totalSeconds: Int,
    timerState: TimerState,
    onExit: () -> Unit
) {
    val context = LocalContext.current

    // ── Lock orientation to landscape ─────────────────────────────────────
    // DisposableEffect runs when the composable enters composition.
    // The lambda inside onDispose runs when it leaves — perfect for cleanup.
    //
    // We lock to landscape when Focus Mode opens.
    // We restore to unspecified (system decides) when it closes.
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val originalOrientation = activity?.requestedOrientation

        // Force landscape — works regardless of auto-rotate setting
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        // Keep screen on during focus mode
        activity?.window?.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.clearFlags(
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
    }

    // ── Hint text fade in ─────────────────────────────────────────────────
    // The "tap anywhere to exit" hint fades in after a short delay.
    // We use a simple state + LaunchedEffect to trigger the fade.
    var hintVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1500)  // wait 1.5s before showing hint
        hintVisible = true
    }

    val hintAlpha by animateFloatAsState(
        targetValue   = if (hintVisible) 0.25f else 0f,  // very subtle
        animationSpec = tween(durationMillis = 1000),
        label         = "hintAlpha"
    )

    // Format seconds to HH:MM:SS
    val hours   = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val timeText = "%02d:%02d:%02d".format(hours, minutes, seconds)

    // ── Root — full screen, tap anywhere to exit ──────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            // Clickable with no ripple — tap anywhere exits focus mode
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null
            ) { onExit() },
        contentAlignment = Alignment.Center
    ) {

        // ── Timer + Aura — centered, massive ─────────────────────────────
        // In landscape the screen is wider than tall.
        // We size the aura to 90% of the screen height so it fits perfectly.
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier         = Modifier.fillMaxSize()
        ) {
            // Use 85% of the shorter dimension (height in landscape)
            val auraSize = maxHeight * 0.85f

            Box(
                contentAlignment = Alignment.Center,
                modifier         = Modifier.size(auraSize)
            ) {
                // Aura layer
                TimerAura(
                    modifier   = Modifier.fillMaxSize(),
                    timerState = timerState,
                    size       = auraSize
                )

                // Timer digits — larger font in focus mode
                TimerDisplay(
                    totalSeconds = totalSeconds,
                    color        = ZenithPlatinum,
                    fontSize     = 96        // bigger than home screen's 86sp
                )
            }
        }

        // ── Category label — top center ───────────────────────────────────
        // Barely visible — just enough context without distraction
        Text(
            text      = "Focus",
            fontSize  = 11.sp,
            fontWeight = FontWeight.Light,
            color     = ZenithMuted.copy(alpha = 0.5f),
            letterSpacing = 3.sp,
            modifier  = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        )

        // ── Hint text — bottom center, fades in after 1.5s ───────────────
        Text(
            text      = "tap anywhere to exit",
            fontSize  = 11.sp,
            fontWeight = FontWeight.Light,
            color     = ZenithMuted,
            letterSpacing = 1.sp,
            modifier  = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .alpha(hintAlpha)
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// EXTENSION FUNCTION — Context.findActivity()
//
// Compose gives us a Context, but we need an Activity to lock orientation.
// Context is sometimes wrapped (ContextWrapper) multiple times.
// This function walks up the wrapper chain until it finds the Activity.
//
// This is a common pattern in Compose — save it, you'll use it again.
// ─────────────────────────────────────────────────────────────────────────────

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}