package com.example.zenith.ui.screens.home

import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.os.Build
import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.domain.goals.GoalProgress
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.components.timerSpokenText
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.HomeViewModel
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────
// FocusScreen — immersive, distraction-free timer on pure black.
//
//   • Opening it turns the phone to landscape straight away and shows only the timer: the
//     logo's two bars (amber goal progress on top) framing wide Michroma digits.
//   • There are no controls. A one-line hint shows for the first 3 s; after that the screen is
//     bare. A single tap does nothing; a double tap anywhere (or Back) goes back to Home, where
//     Pause and Stop live. The timer keeps running.
//   • System bars hidden, screen kept awake, Do Not Disturb on if permitted.
// ─────────────────────────────────────────────────────────────────────────────

private const val HINT_VISIBLE_MS = 3000L
private val FocusBlack = Color(0xFF000000)

@Composable
fun FocusScreen(
    totalSeconds: Int,
    timerState: TimerState,
    onExit: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val goalProgress by viewModel.goalProgress.collectAsStateWithLifecycle()

    // ── Landscape, immersive mode, keep-awake and Do Not Disturb ────────────
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val window = activity?.window

        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE

        window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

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
            } catch (e: Exception) {
                Log.e("FocusScreen", "Could not set DND filter: ${e.message}", e)
            }
        }

        onDispose {
            activity?.requestedOrientation = previousOrientation
            window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            if (window != null) {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }

            if (hasDndPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && notificationManager != null) {
                try {
                    notificationManager.setInterruptionFilter(previousDndFilter)
                } catch (e: Exception) {
                    Log.e("FocusScreen", "Could not restore DND filter: ${e.message}", e)
                }
            }
        }
    }

    // A session stopped elsewhere (the notification) ends focus mode; Home then shows the note sheet.
    LaunchedEffect(timerState) {
        if (timerState == TimerState.IDLE) onExit()
    }

    // The leave hint shows for the first few seconds, then fades for good.
    var hintShown by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(HINT_VISIBLE_MS)
        hintShown = false
    }
    val hintAlpha by animateFloatAsState(
        targetValue = if (hintShown) 1f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "hintAlpha"
    )

    val leaveLabel = stringResource(R.string.focus_leave_action)
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(FocusBlack)
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onExit() }) }
            // Screen readers can't double-tap a bare screen, so offer the same exit as its click action.
            .semantics { onClick(label = leaveLabel) { onExit(); true } }
    ) {
        FocusClock(
            totalSeconds = totalSeconds,
            paused = timerState == TimerState.PAUSED,
            subject = selectedCategory,
            goal = goalProgress,
            modifier = Modifier.fillMaxSize()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 22.dp)
                .alpha(hintAlpha)
                .border(1.dp, Color.White.copy(alpha = 0.12f), ShapePill)
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .clearAndSetSemantics {}
        ) {
            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = ZenithSilver, modifier = Modifier.size(16.dp))
            Text(
                text = stringResource(R.string.focus_hint_double_tap),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithSilver
            )
        }
    }
}

@Composable
private fun goalCaption(goal: GoalProgress): String {
    val studied = goal.studiedSeconds / 60
    val total = goal.goalSeconds / 60
    return if (goal.isMet) {
        stringResource(R.string.goal_strip_met, total)
    } else {
        stringResource(R.string.focus_goal_caption, studied, total, (total - studied).coerceAtLeast(0))
    }
}

// ── The clock: goal bar, wide digits, the Z's base, subject and goal caption ──

@Composable
private fun FocusClock(
    totalSeconds: Int,
    paused: Boolean,
    subject: String,
    goal: GoalProgress,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
        val blockWidth = (maxWidth * 0.76f).coerceAtMost(640.dp)
        // Michroma digits are ~0.8 of the block width at 96 sp when the block is 640 dp.
        val digitSize = (blockWidth.value * 0.15f).sp
        val spoken = timerSpokenText(totalSeconds)
        val goalDescription = stringResource(
            R.string.goal_strip_a11y, goal.studiedSeconds / 60, goal.goalSeconds / 60
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .width(blockWidth)
        ) {
            GoalBar(
                fraction = goal.fraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .semantics { contentDescription = goalDescription }
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = formatClock(totalSeconds),
                style = ZenithTimerTextStyle.copy(fontSize = digitSize, lineHeight = digitSize),
                // A session paused from the notification shows dimmed digits instead of a frozen look-alike.
                color = ZenithPlatinum.copy(alpha = if (paused) 0.45f else 1f),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clearAndSetSemantics { contentDescription = spoken }
            )
            Spacer(Modifier.height(24.dp))
            BaseBar(Modifier.fillMaxWidth().height(6.dp))
            Spacer(Modifier.height(16.dp))
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(ZenithAmber))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = subject.uppercase(),
                        style = ZenithTimerTextStyle.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 3.sp),
                        color = ZenithSilver,
                        maxLines = 1
                    )
                }
                Text(
                    text = goalCaption(goal).uppercase(),
                    style = ZenithTimerTextStyle.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 3.sp),
                    color = ZenithSilver,
                    maxLines = 1
                )
            }
        }
    }
}

// Amber goal progress; the right end is cut on the same slant as the Z.
@Composable
private fun GoalBar(fraction: Float, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(Color.White.copy(alpha = 0.10f))
        val w = size.width * fraction.coerceIn(0f, 1f)
        if (w > 0f) {
            val cut = minOf(24.dp.toPx(), w)
            val path = Path().apply {
                moveTo(0f, 0f); lineTo(w, 0f); lineTo(w - cut, size.height); lineTo(0f, size.height); close()
            }
            drawPath(path, ZenithAmber)
        }
    }
}

// The Z's base: the left end is cut on the slant.
@Composable
private fun BaseBar(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cut = 14.dp.toPx()
        val path = Path().apply {
            moveTo(cut, 0f); lineTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
        }
        drawPath(path, ZenithPlatinum.copy(alpha = 0.6f))
    }
}

private fun formatClock(totalSeconds: Int): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", h, m, s)
}

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
