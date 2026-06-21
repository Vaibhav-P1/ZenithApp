package com.example.zenith.ui.screens.home

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zenith.ui.components.TimerAura
import com.example.zenith.ui.components.TimerDisplay
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.*
import kotlinx.coroutines.delay

// ─────────────────────────────────────────────────────────────────────────────
// HomeScreen — The heart of Zenith
//
// This is a self-contained screen for now — the timer logic lives directly
// here as local state. In Phase 2 we will lift this into HomeViewModel
// so the timer survives navigation and configuration changes.
//
// What you'll learn here:
//   • remember / mutableStateOf — local UI state
//   • LaunchedEffect — runs a coroutine tied to a composable's lifecycle
//   • AnimatedVisibility — shows/hides UI with animation
//   • Modifier chain — how Compose builds layouts declaratively
//   • Box — layering composables on top of each other (used for aura + timer)
// ─────────────────────────────────────────────────────────────────────────────

// Temporary category data — will come from Room via ViewModel in Phase 2
private val defaultCategories = listOf(
    "DSA", "Android", "DBMS", "OS", "CN", "ML", "Aptitude"
)

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier
) {

    // ── Local state ───────────────────────────────────────────────────────
    // These will move to HomeViewModel in Phase 2.
    // For now they live here so you can see the screen work immediately.

    // Raw seconds elapsed — drives both TimerDisplay and TimerAura
    var totalSeconds by remember { mutableStateOf(0) }

    // Which timer state are we in
    var timerState by remember { mutableStateOf(TimerState.IDLE) }

    // Which category is selected
    var selectedCategory by remember { mutableStateOf("DSA") }

    // ── Timer tick ────────────────────────────────────────────────────────
    // LaunchedEffect runs a coroutine when the composable enters composition.
    // The key `timerState` means: restart this coroutine whenever timerState
    // changes. So when you press Start, the tick loop begins.
    // When you press Pause or Stop, timerState changes → loop restarts
    // → the new loop immediately checks and does nothing if not RUNNING.
    LaunchedEffect(key1 = timerState) {
        while (timerState == TimerState.RUNNING) {
            delay(1000L)          // wait 1 real second
            totalSeconds++        // increment — triggers TimerDisplay recompose
        }
    }

    // ── Root layout ───────────────────────────────────────────────────────
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Spacer(modifier = Modifier.height(56.dp))  // status bar clearance

        // ── Top label ─────────────────────────────────────────────────────
        ZenithTopLabel(timerState = timerState, selectedCategory = selectedCategory)

        Spacer(modifier = Modifier.height(48.dp))

        // ── Timer + Aura ──────────────────────────────────────────────────
        // Box layers TimerAura (behind) and TimerDisplay (in front).
        // Both are centered inside the Box.
        TimerSection(
            totalSeconds  = totalSeconds,
            timerState    = timerState
        )

        Spacer(modifier = Modifier.height(48.dp))

        // ── Timer controls ────────────────────────────────────────────────
        TimerControls(
            timerState = timerState,
            onStart    = { timerState = TimerState.RUNNING },
            onPause    = { timerState = TimerState.PAUSED  },
            onResume   = { timerState = TimerState.RUNNING },
            onStop     = {
                timerState   = TimerState.IDLE
                totalSeconds = 0
            }
        )

        Spacer(modifier = Modifier.height(40.dp))

        // ── Category selector ─────────────────────────────────────────────
        CategorySelector(
            categories       = defaultCategories,
            selectedCategory = selectedCategory,
            onCategorySelect = { selectedCategory = it }
        )

        Spacer(modifier = Modifier.height(40.dp))

        // ── Quick stats ───────────────────────────────────────────────────
        // Hardcoded for now — will come from ViewModel in Phase 2
        QuickStats()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// PRIVATE COMPOSABLES
// ─────────────────────────────────────────────────────────────────────────────

// Top label — shows current state and selected category
@Composable
private fun ZenithTopLabel(
    timerState: TimerState,
    selectedCategory: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {

        Text(
            text = when (timerState) {
                TimerState.IDLE    -> "Ready to focus"
                TimerState.RUNNING -> "Currently studying"
                TimerState.PAUSED  -> "Session paused"
            },
            fontSize  = 13.sp,
            fontWeight = FontWeight.Normal,
            color     = ZenithMuted,
            letterSpacing = 1.2.sp
        )

        // Only show category when timer is active
        AnimatedVisibility(
            visible = timerState != TimerState.IDLE,
            enter   = fadeIn() + slideInVertically(),
            exit    = fadeOut() + slideOutVertically()
        ) {
            Text(
                text      = selectedCategory,
                fontSize  = 16.sp,
                fontWeight = FontWeight.Light,
                color     = ZenithPlatinum,
                modifier  = Modifier.padding(top = 4.dp)
            )
        }
    }
}

// Timer + living aura — layered with Box
@Composable
private fun TimerSection(
    totalSeconds: Int,
    timerState: TimerState
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(300.dp)
    ) {

        // Layer 1 — Aura (drawn behind the timer digits)
        TimerAura(
            modifier   = Modifier.size(300.dp),
            timerState = timerState,
            size       = 300.dp
        )

        // Layer 2 — Timer digits (drawn on top of aura)
        TimerDisplay(
            totalSeconds = totalSeconds,
            color        = ZenithPlatinum
        )
    }
}

// Start / Pause / Resume / Stop buttons
@Composable
private fun TimerControls(
    timerState: TimerState,
    onStart:  () -> Unit,
    onPause:  () -> Unit,
    onResume: () -> Unit,
    onStop:   () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {

        when (timerState) {

            // ── IDLE: only Start ──────────────────────────────────────────
            TimerState.IDLE -> {
                ZenithPrimaryButton(
                    label   = "Start",
                    onClick = onStart
                )
            }

            // ── RUNNING: Pause + Stop ─────────────────────────────────────
            TimerState.RUNNING -> {
                ZenithSecondaryButton(
                    label   = "Stop",
                    onClick = onStop
                )
                ZenithPrimaryButton(
                    label   = "Pause",
                    onClick = onPause
                )
            }

            // ── PAUSED: Resume + Stop ─────────────────────────────────────
            TimerState.PAUSED -> {
                ZenithSecondaryButton(
                    label   = "Stop",
                    onClick = onStop
                )
                ZenithPrimaryButton(
                    label   = "Resume",
                    onClick = onResume
                )
            }
        }
    }
}

// Primary button — platinum fill, dark text
@Composable
private fun ZenithPrimaryButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(ZenithPlatinum)
            .clickable { onClick() }
            .padding(horizontal = 36.dp, vertical = 14.dp)
    ) {
        Text(
            text      = label,
            fontSize  = 15.sp,
            fontWeight = FontWeight.Medium,
            color     = ZenithBlack,
            letterSpacing = 0.5.sp
        )
    }
}

// Secondary button — transparent fill, platinum border
@Composable
private fun ZenithSecondaryButton(
    label: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .border(
                width = 1.dp,
                color = ZenithBorderMid,
                shape = RoundedCornerShape(50.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 28.dp, vertical = 14.dp)
    ) {
        Text(
            text      = label,
            fontSize  = 15.sp,
            fontWeight = FontWeight.Normal,
            color     = ZenithSilver,
            letterSpacing = 0.5.sp
        )
    }
}

// Horizontal scrolling category chips
@Composable
private fun CategorySelector(
    categories: List<String>,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit
) {
    Column {
        Text(
            text      = "Category",
            fontSize  = 11.sp,
            color     = ZenithMuted,
            letterSpacing = 1.0.sp,
            modifier  = Modifier.padding(bottom = 12.dp)
        )

        // LazyRow — horizontally scrollable, only renders visible items
        // More efficient than Row for long lists
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding        = PaddingValues(horizontal = 0.dp)
        ) {
            items(categories) { category ->
                CategoryChip(
                    label      = category,
                    isSelected = category == selectedCategory,
                    onClick    = { onCategorySelect(category) }
                )
            }
        }
    }
}

// Single category chip
@Composable
private fun CategoryChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    // Animate background color change when selection changes
    val backgroundColor by animateColorAsState(
        targetValue = if (isSelected) ZenithSurfaceVar else Color.Transparent,
        label       = "chipBg"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) ZenithBorderStrong else ZenithBorderSubtle,
        label       = "chipBorder"
    )

    val textColor by animateColorAsState(
        targetValue = if (isSelected) ZenithPlatinum else ZenithSilver,
        label       = "chipText"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(backgroundColor)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(50.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text      = label,
            fontSize  = 13.sp,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
            color     = textColor
        )
    }
}

// Quick stats row — Today / This Week / Streak
@Composable
private fun QuickStats() {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            label = "Today",
            value = "0h 0m",
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "This Week",
            value = "0h 0m",
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = "Streak",
            value = "0 Days",
            modifier = Modifier.weight(1f),
            valueColor = ZenithAmber        // streak gets warm amber color
        )
    }
}

// Individual stat card
@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = ZenithPlatinum
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(
                width = 1.dp,
                color = ZenithBorderSubtle,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(vertical = 16.dp, horizontal = 12.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text      = value,
                fontSize  = 16.sp,
                fontWeight = FontWeight.Light,
                color     = valueColor,
                textAlign = TextAlign.Center,
                modifier  = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text      = label,
                fontSize  = 11.sp,
                color     = ZenithMuted,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center,
                modifier  = Modifier.fillMaxWidth()
            )
        }
    }
}