package com.example.zenith.ui.screens.home

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Log
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.ui.components.TimerDisplay
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.HomeViewModel

// ─────────────────────────────────────────────────────────────────────────────
// FocusScreen — Immersive full-screen distraction-free timer
//
// Requirements:
//   • Pure OLED black full-screen — status bar & navigation bar hidden
//   • Large timer display (NO circle ring)
//   • Tap ANYWHERE on screen to exit focus mode
//   • Automatic Do Not Disturb (DND) activation upon enter & restoration on exit
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FocusScreen(
    totalSeconds: Int,
    timerState: TimerState,
    onExit: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()

    var isDndActive by remember { mutableStateOf(false) }

    // ── Full-screen Immersive Mode & Do Not Disturb (DND) ─────────────────
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window

        // 1. Lock screen to landscape & keep screen awake
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // 2. Hide Status Bar & Navigation Bar (System UI Notification Bar)
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        // 3. Do Not Disturb (DND) Activation
        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

        var previousDndFilter = NotificationManager.INTERRUPTION_FILTER_ALL
        val hasDndPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notificationManager?.isNotificationPolicyAccessGranted == true
        } else false

        if (hasDndPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
            try {
                previousDndFilter = notificationManager.currentInterruptionFilter
                notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
                isDndActive = true
            } catch (e: Exception) {
                Log.e("FocusScreen", "Could not set DND filter: ${e.message}", e)
            }
        }

        onDispose {
            // Restore System Bars & Orientation
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            if (window != null) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }

            // Restore DND state
            if (hasDndPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
                try {
                    notificationManager.setInterruptionFilter(previousDndFilter)
                } catch (e: Exception) {
                    Log.e("FocusScreen", "Could not restore DND filter: ${e.message}", e)
                }
            }
        }
    }

    // Hint text fade-in
    var hintVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1200)
        hintVisible = true
    }

    val hintAlpha by animateFloatAsState(
        targetValue   = if (hintVisible) 0.35f else 0f,
        animationSpec = tween(durationMillis = 1000),
        label         = "hintAlpha"
    )

    // ── Root Canvas — Tap ANYWHERE to exit Focus Mode ───────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF030303))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null
            ) { onExit() },
        contentAlignment = Alignment.Center
    ) {

        // ── Top Header — Category Name & DND Badge ─────────────────────────
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            // Category Label
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(50.dp))
                        .background(if (timerState == TimerState.RUNNING) ZenithEmerald else ZenithAmber)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text          = selectedCategory.uppercase(),
                    fontSize      = 12.sp,
                    fontWeight    = FontWeight.Medium,
                    color         = ZenithSilver,
                    letterSpacing = 2.sp
                )
            }

            // DND Badge
            if (isDndActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithSurfaceVar)
                        .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text          = "🌙 DND ACTIVE",
                        fontSize      = 10.sp,
                        fontWeight    = FontWeight.Medium,
                        color         = ZenithAmber,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // ── Center Stage — Large Timer Display (NO CIRCLE) ────────────────
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier         = Modifier.fillMaxSize()
        ) {
            // Scale font size safely based on screen height
            val focusFontSize = (maxHeight.value * 0.38f).coerceIn(80f, 110f).toInt()

            TimerDisplay(
                totalSeconds = totalSeconds,
                color        = ZenithPlatinum,
                fontSize     = focusFontSize,
                fontWeight   = FontWeight.ExtraLight
            )
        }

        // ── Bottom Hint — Tap anywhere to exit ────────────────────────────
        Text(
            text          = "tap anywhere to exit",
            fontSize      = 11.sp,
            fontWeight    = FontWeight.Light,
            color         = ZenithMuted,
            letterSpacing = 1.2.sp,
            modifier      = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .alpha(hintAlpha)
        )
    }
}

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}