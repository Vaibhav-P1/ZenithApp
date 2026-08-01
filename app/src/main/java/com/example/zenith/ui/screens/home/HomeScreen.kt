package com.example.zenith.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.data.local.entity.Category
import com.example.zenith.ui.components.AddCategorySheet
import com.example.zenith.ui.components.TimerAura
import com.example.zenith.ui.components.TimerDisplay
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.*
import com.example.zenith.viewmodel.HomeViewModel

// ─────────────────────────────────────────────────────────────────────────────
// HomeScreen — now powered by HomeViewModel
//
// Key change from Phase 1:
//   Before: state lived in HomeScreen with remember { }
//   Now:    state lives in HomeViewModel, screen just observes it
//
// collectAsStateWithLifecycle — collects a Flow/StateFlow as Compose State,
// but automatically pauses collection when the app is backgrounded.
// This saves battery vs plain collectAsState().
// ─────────────────────────────────────────────────────────────────────────────



@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
    onEnterFocusMode: (seconds: Int, state: TimerState) -> Unit
) {
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { /* Optional: handle granted/denied */ }

    // ── Wrapped start action — requests permission then starts ────────────
    val handleStart = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(
                android.Manifest.permission.POST_NOTIFICATIONS
            )
        }
        viewModel.onStart()
    }

    val timerState       by viewModel.timerState.collectAsStateWithLifecycle()
    val totalSeconds     by viewModel.totalSeconds.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val todaySeconds     by viewModel.todaySeconds.collectAsStateWithLifecycle()
    val weekSeconds      by viewModel.weekSeconds.collectAsStateWithLifecycle()
    val currentStreak    by viewModel.currentStreak.collectAsStateWithLifecycle()

    // ── Category sheet state ──────────────────────────────────────────────
    var showAddSheet      by remember { mutableStateOf(false) }
    var categoryToDelete  by remember { mutableStateOf<Category?>(null) }

    val categories by viewModel.categories.collectAsStateWithLifecycle()


    // Normal home UI always in the tree
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
//        Spacer(modifier = Modifier.height(56.dp))

        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

        ZenithTopLabel(
            timerState       = timerState,
            selectedCategory = selectedCategory
        )

        Spacer(modifier = Modifier.height(48.dp))

        TimerSection(
            totalSeconds = totalSeconds,
            timerState   = timerState
        )

        Spacer(modifier = Modifier.height(32.dp))

        TimerControls(
            timerState = timerState,
            onStart    = handleStart,
            onPause    = viewModel::onPause,
            onResume   = viewModel::onResume,
            onStop     = viewModel::onStop
        )

        Spacer(modifier = Modifier.height(16.dp))

        AnimatedVisibility(
            visible = timerState == TimerState.RUNNING,
            enter   = fadeIn() + slideInVertically(),
            exit    = fadeOut() + slideOutVertically()
        ) {
            FocusButton(onClick = {onEnterFocusMode(totalSeconds, timerState)})
        }

        Spacer(modifier = Modifier.height(40.dp))

        CategorySelector(
            categories       = categories,
            selectedCategory = selectedCategory,
            timerRunning     = timerState != TimerState.IDLE,
            onCategorySelect = viewModel::onCategorySelect,
            onAddClick       = { showAddSheet = true },
            onDeleteRequest  = { categoryToDelete = it }
        )

        Spacer(modifier = Modifier.height(40.dp))

        QuickStats(
            todaySeconds  = todaySeconds,
            weekSeconds   = weekSeconds,
            currentStreak = currentStreak
        )

        // ── Add category bottom sheet ─────────────────────────────────────────
        if (showAddSheet) {
            AddCategorySheet(
                onDismiss = { showAddSheet = false },
                onAdd     = { name -> viewModel.addCategory(name) }
            )
        }

        // ── Delete confirmation dialog ────────────────────────────────────────
        categoryToDelete?.let { category ->
            DeleteCategoryDialog(
                categoryName = category.name,
                isDefault    = category.isDefault,
                onConfirm    = {
                    viewModel.deleteCategory(category)
                    categoryToDelete = null
                },
                onDismiss = { categoryToDelete = null }
            )
        }
    }


}



// ── Helper: format seconds → "2h 14m" ────────────────────────────────────────
private fun formatSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return "${h}h ${m}m"
}

// ─────────────────────────────────────────────────────────────────────────────
// PRIVATE COMPOSABLES — same as before, QuickStats now takes real values
// ─────────────────────────────────────────────────────────────────────────────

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
            fontSize      = 13.sp,
            fontWeight    = FontWeight.Normal,
            color         = ZenithMuted,
            letterSpacing = 1.2.sp
        )

        AnimatedVisibility(
            visible = timerState != TimerState.IDLE,
            enter   = fadeIn() + slideInVertically(),
            exit    = fadeOut() + slideOutVertically()
        ) {
            Text(
                text       = selectedCategory,
                fontSize   = 16.sp,
                fontWeight = FontWeight.Light,
                color      = ZenithPlatinum,
                modifier   = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun TimerSection(
    totalSeconds: Int,
    timerState: TimerState
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier         = Modifier.size(320.dp)
    ) {
        TimerAura(
            modifier   = Modifier.size(320.dp),
            timerState = timerState,
            size       = 320.dp
        )
        TimerDisplay(
            totalSeconds = totalSeconds,
            color        = ZenithPlatinum
        )
    }
}

@Composable
private fun TimerControls(
    timerState: TimerState,
    onStart:    () -> Unit,
    onPause:    () -> Unit,
    onResume:   () -> Unit,
    onStop:     () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        when (timerState) {
            TimerState.IDLE -> {
                ZenithPrimaryButton(label = "Start", onClick = onStart)
            }
            TimerState.RUNNING -> {
                ZenithSecondaryButton(label = "Stop",  onClick = onStop)
                ZenithPrimaryButton(label  = "Pause", onClick = onPause)
            }
            TimerState.PAUSED -> {
                ZenithSecondaryButton(label = "Stop",   onClick = onStop)
                ZenithPrimaryButton(label  = "Resume", onClick = onResume)
            }
        }
    }
}

@Composable
private fun ZenithPrimaryButton(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(ZenithPlatinum)
            .clickable { onClick() }
            .padding(horizontal = 36.dp, vertical = 14.dp)
    ) {
        Text(
            text          = label,
            fontSize      = 15.sp,
            fontWeight    = FontWeight.Medium,
            color         = ZenithBlack,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun ZenithSecondaryButton(label: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
            .clickable { onClick() }
            .padding(horizontal = 28.dp, vertical = 14.dp)
    ) {
        Text(
            text          = label,
            fontSize      = 15.sp,
            fontWeight    = FontWeight.Normal,
            color         = ZenithSilver,
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun CategorySelector(
    categories: List<Category>,
    selectedCategory: String,
    timerRunning: Boolean,
    onCategorySelect: (String) -> Unit,
    onAddClick: () -> Unit,
    onDeleteRequest: (Category) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text          = "Category",
            fontSize      = 11.sp,
            color         = ZenithMuted,
            letterSpacing = 1.0.sp,
            modifier      = Modifier.padding(bottom = 12.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding        = PaddingValues(horizontal = 2.dp)
        ) {
            items(
                items = categories,
                key   = { it.id }
            ) { category ->
                CategoryChip(
                    label        = category.name,
                    isSelected   = category.name == selectedCategory,
                    timerRunning = timerRunning,
                    onClick      = { onCategorySelect(category.name) },
                    onLongPress  = { onDeleteRequest(category) }
                )
            }

            // ── Add button — always last ──────────────────────────────────
            item {
                AddCategoryChip(onClick = onAddClick)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(
    label: String,
    isSelected: Boolean,
    timerRunning: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(
                if (isSelected) ZenithSurfaceVar else Color.Transparent
            )
            .border(
                width = 1.dp,
                color = if (isSelected) ZenithBorderStrong else ZenithBorderMid,
                shape = RoundedCornerShape(50.dp)
            )
            .combinedClickable(
                onClick    = {
                    // Can't switch category while timer is running
                    if (!timerRunning) onClick()
                },
                onLongClick = onLongPress
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text       = label.take(14) + if (label.length > 14) "…" else "",
            fontSize   = 13.sp,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
            color      = if (isSelected) ZenithPlatinum else ZenithSilver,
            maxLines   = 1
        )
    }
}

@Composable
private fun AddCategoryChip(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(Color.Transparent)
            .border(
                width = 1.dp,
                color = ZenithBorderMid,
                shape = RoundedCornerShape(50.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text       = "+ Add",
            fontSize   = 13.sp,
            fontWeight = FontWeight.Normal,
            color      = ZenithSilver
        )
    }
}

@Composable
private fun DeleteCategoryDialog(
    categoryName: String,
    isDefault: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest  = onDismiss,
        containerColor    = ZenithSurface,
        titleContentColor = ZenithPlatinum,
        textContentColor  = ZenithSilver,
        title = {
            Text(
                text       = "Delete \"$categoryName\"?",
                fontSize   = 17.sp,
                fontWeight = FontWeight.Light
            )
        },
        text = {
            Text(
                text     = if (isDefault)
                    "This is a default category. Your past sessions will remain in your history."
                else
                    "Your past sessions in this category will remain in your history.",
                fontSize = 14.sp,
                color    = ZenithSilver
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text  = "Delete",
                    color = ZenithRose,
                    fontWeight = FontWeight.Medium
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text  = "Cancel",
                    color = ZenithSilver
                )
            }
        }
    )
}

@Composable
private fun QuickStats(
    todaySeconds: Int,
    weekSeconds: Int,
    currentStreak: Int
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            label    = "Today",
            value    = formatSeconds(todaySeconds),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label    = "This Week",
            value    = formatSeconds(weekSeconds),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label      = "Streak",
            value      = "$currentStreak Days",
            modifier   = Modifier.weight(1f),
            valueColor = ZenithAmber
        )
    }
}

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
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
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
                text          = label,
                fontSize      = 11.sp,
                color         = ZenithMuted,
                letterSpacing = 0.8.sp,
                textAlign     = TextAlign.Center,
                modifier      = Modifier.fillMaxWidth()
            )
        }
    }
}

// Focus button — minimal, text-only, appears when timer is running
@Composable
private fun FocusButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .border(
                width = 1.dp,
                color = ZenithBorderMid,
                shape = RoundedCornerShape(50.dp)
            )
            .clip(RoundedCornerShape(50.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 24.dp, vertical = 10.dp)
    ) {
        Text(
            text          = "⊙  Focus Mode",
            fontSize      = 13.sp,
            fontWeight    = FontWeight.Light,
            color         = ZenithSilver,    // ← brighter than ZenithMuted
            letterSpacing = 1.5.sp
        )
    }
}