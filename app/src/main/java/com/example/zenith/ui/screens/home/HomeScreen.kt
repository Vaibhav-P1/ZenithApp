package com.example.zenith.ui.screens.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.data.local.entity.Category
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.zenith.ui.components.AddCategorySheet
import com.example.zenith.ui.components.NoteSheet
import com.example.zenith.ui.components.TimerAura
import com.example.zenith.ui.components.TimerDisplay
import com.example.zenith.ui.components.TimerState
import com.example.zenith.ui.theme.*
import com.example.zenith.domain.timer.InterruptReason
import com.example.zenith.viewmodel.HomeViewModel
import com.example.zenith.viewmodel.SessionNotice

// ─────────────────────────────────────────────────────────────────────────────
// HomeScreen — Modern, premium focus interface with Vector Icons & zero informal emojis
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
    val goalProgress     by viewModel.goalProgress.collectAsStateWithLifecycle()

    var showAddSheet     by remember { mutableStateOf(false) }
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }

    val categories by viewModel.categories.collectAsStateWithLifecycle()

    // Sessions recorded before accounts existed: only an explicit confirmation assigns or deletes them.
    val showLegacyPrompt by viewModel.showLegacyPrompt.collectAsStateWithLifecycle()
    val legacy by viewModel.legacyData.collectAsStateWithLifecycle()
    var confirmLegacyDelete by remember { mutableStateOf(false) }
    if (showLegacyPrompt) {
        val resources = androidx.compose.ui.platform.LocalContext.current.resources
        val duration = formatLegacyDuration(legacy.seconds)
        AlertDialog(
            onDismissRequest = viewModel::dismissLegacyPrompt,
            title = { Text(androidx.compose.ui.res.stringResource(R.string.legacy_title)) },
            text = {
                Column {
                    Text(
                        if (legacy.sessions > 0) {
                            resources.getString(R.string.legacy_message, legacy.sessions, duration)
                        } else {
                            resources.getString(R.string.legacy_message_categories_only, legacy.customCategories)
                        }
                    )
                    TextButton(onClick = { confirmLegacyDelete = true }) {
                        Text(androidx.compose.ui.res.stringResource(R.string.legacy_delete))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::claimLegacyData) {
                    Text(androidx.compose.ui.res.stringResource(R.string.legacy_claim))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLegacyPrompt) {
                    Text(androidx.compose.ui.res.stringResource(R.string.legacy_not_now))
                }
            }
        )
    }
    if (confirmLegacyDelete) {
        AlertDialog(
            onDismissRequest = { confirmLegacyDelete = false },
            title = { Text(androidx.compose.ui.res.stringResource(R.string.legacy_delete_title)) },
            text = { Text(androidx.compose.ui.res.stringResource(R.string.legacy_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmLegacyDelete = false
                    viewModel.discardLegacyData()
                }) { Text(androidx.compose.ui.res.stringResource(R.string.legacy_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmLegacyDelete = false }) {
                    Text(androidx.compose.ui.res.stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // One-time notices: a too-short session (toast) or a recovered session (dialog).
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(notice) {
        if (notice is SessionNotice.TooShort) {
            android.widget.Toast.makeText(
                context, context.getString(R.string.session_too_short), android.widget.Toast.LENGTH_SHORT
            ).show()
            viewModel.dismissNotice()
        }
    }
    (notice as? SessionNotice.Interrupted)?.let { interrupted ->
        val minutes = interrupted.seconds / 60
        AlertDialog(
            onDismissRequest = viewModel::dismissNotice,
            title = { Text(context.getString(R.string.notice_interrupted_title)) },
            text = {
                Text(
                    context.getString(
                        when (interrupted.reason) {
                            InterruptReason.REBOOT        -> R.string.notice_interrupted_reboot
                            InterruptReason.PROCESS_DEATH -> R.string.notice_interrupted_process
                            InterruptReason.CAP           -> R.string.notice_interrupted_cap
                        },
                        minutes
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissNotice) {
                    Text(context.getString(R.string.notice_ok))
                }
            }
        )
    }

    // Optional note right after a session is saved. The session is already stored; skipping is fine.
    val pendingNote by viewModel.pendingNote.collectAsStateWithLifecycle()
    pendingNote?.let { pending ->
        NoteSheet(
            title = context.getString(R.string.note_after_title, pending.seconds / 60),
            hint = context.getString(R.string.note_hint),
            confirmLabel = context.getString(R.string.note_save),
            dismissLabel = context.getString(R.string.note_skip),
            onConfirm = viewModel::saveNote,
            onDismiss = viewModel::skipNote
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ZenithBlack)
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        val statusBarHeight = WindowInsets.statusBars
            .asPaddingValues()
            .calculateTopPadding()

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(statusBarHeight + 12.dp))

            // ── Top Header Bar — Official Zenith Logo Top-Left & Active Category Top-Right ──
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                // Top-Left: Solid White Zenith Logo
                Image(
                    painter            = painterResource(id = R.drawable.ic_zenith_logo_white),
                    contentDescription = "Zenith",
                    modifier           = Modifier
                        .width(105.dp)
                        .height(22.dp),
                    contentScale       = ContentScale.Fit
                )

                // Top-Right: Active Category Badge Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(ZenithSurfaceVar)
                        .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(50.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector        = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint               = ZenithAmber,
                            modifier           = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text       = selectedCategory,
                            fontSize   = 12.sp,
                            color      = ZenithSilver,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── Session Status Subtitle ─────────────────────────────────────
            Text(
                text = when (timerState) {
                    TimerState.IDLE    -> "READY TO FOCUS"
                    TimerState.RUNNING -> "SESSION ACTIVE"
                    TimerState.PAUSED  -> "SESSION PAUSED"
                },
                fontSize      = 11.sp,
                fontWeight    = FontWeight.Medium,
                color         = ZenithAmber,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            // ── Timer & Living Aura Particle Stage (Unclipped 00:00:00) ──────
            TimerSection(
                totalSeconds = totalSeconds,
                timerState   = timerState
            )

            Spacer(modifier = Modifier.height(18.dp))

            // ── Primary Action Controls with Vector Icons ─────────────────────
            TimerControls(
                timerState = timerState,
                onStart    = handleStart,
                onPause    = viewModel::onPause,
                onResume   = viewModel::onResume,
                onStop     = viewModel::onStop
            )

            Spacer(modifier = Modifier.height(12.dp))

            // ── Focus Mode Quick Action Button with Vector Icon ──────────────
            AnimatedVisibility(
                visible = timerState == TimerState.RUNNING,
                enter   = fadeIn() + slideInVertically(),
                exit    = fadeOut() + slideOutVertically()
            ) {
                FocusButton(onClick = { onEnterFocusMode(totalSeconds, timerState) })
            }
        }

        // ── Bottom Controls & Stats Group ────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CategorySelector(
                categories       = categories,
                selectedCategory = selectedCategory,
                timerRunning     = timerState != TimerState.IDLE,
                onCategorySelect = viewModel::onCategorySelect,
                onAddClick       = { showAddSheet = true },
                onDeleteRequest  = { categoryToDelete = it }
            )

            Spacer(modifier = Modifier.height(14.dp))

            GoalStrip(progress = goalProgress)

            Spacer(modifier = Modifier.height(14.dp))

            QuickStats(
                todaySeconds  = todaySeconds,
                weekSeconds   = weekSeconds,
                currentStreak = currentStreak
            )
        }
    }

    // ── Add category bottom sheet ─────────────────────────────────────────────
    if (showAddSheet) {
        AddCategorySheet(
            onDismiss = { showAddSheet = false },
            onAdd     = { name -> viewModel.addCategory(name) }
        )
    }

    // ── Delete confirmation dialog ────────────────────────────────────────────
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

// ─────────────────────────────────────────────────────────────────────────────
// PRIVATE COMPOSABLES
// ─────────────────────────────────────────────────────────────────────────────

private fun formatSeconds(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
private fun TimerSection(
    totalSeconds: Int,
    timerState: TimerState
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier         = Modifier
            .fillMaxWidth()
            .height(160.dp)
    ) {
        // Living Aura Particles (Orbiting stars & shimmering dots)
        TimerAura(
            modifier   = Modifier.fillMaxSize(),
            timerState = timerState,
            size       = 160.dp
        )

        // Tabular Figure Timer Display — fontSize = 52 to ensure 00:00:00 NEVER clips
        TimerDisplay(
            totalSeconds = totalSeconds,
            fontSize     = 52,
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
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        when (timerState) {
            TimerState.IDLE -> {
                ZenithPrimaryIconButton(
                    label   = "Start Session",
                    icon    = Icons.Rounded.PlayArrow,
                    onClick = onStart
                )
            }
            TimerState.RUNNING -> {
                ZenithSecondaryIconButton(
                    label   = "Stop",
                    icon    = Icons.Rounded.Stop,
                    onClick = onStop
                )
                ZenithPrimaryIconButton(
                    label   = "Pause",
                    icon    = Icons.Rounded.Pause,
                    onClick = onPause
                )
            }
            TimerState.PAUSED -> {
                ZenithSecondaryIconButton(
                    label   = "Stop",
                    icon    = Icons.Rounded.Stop,
                    onClick = onStop
                )
                ZenithPrimaryIconButton(
                    label   = "Resume",
                    icon    = Icons.Rounded.PlayArrow,
                    onClick = onResume
                )
            }
        }
    }
}

@Composable
private fun ZenithPrimaryIconButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(ZenithPlatinum)
            .clickable { onClick() }
            .padding(horizontal = 28.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = icon,
                contentDescription = null,
                tint               = ZenithBlack,
                modifier           = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text          = label,
                fontSize      = 15.sp,
                fontWeight    = FontWeight.Medium,
                color         = ZenithBlack,
                letterSpacing = 0.4.sp
            )
        }
    }
}

@Composable
private fun ZenithSecondaryIconButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
            .clickable { onClick() }
            .padding(horizontal = 22.dp, vertical = 13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = icon,
                contentDescription = null,
                tint               = ZenithSilver,
                modifier           = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text          = label,
                fontSize      = 15.sp,
                fontWeight    = FontWeight.Normal,
                color         = ZenithSilver,
                letterSpacing = 0.4.sp
            )
        }
    }
}

@Composable
private fun FocusButton(onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .padding(horizontal = 22.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = Icons.Rounded.FitScreen,
                contentDescription = null,
                tint               = ZenithSilver,
                modifier           = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text          = "Fullscreen Focus",
                fontSize      = 12.sp,
                fontWeight    = FontWeight.Light,
                color         = ZenithSilver,
                letterSpacing = 1.2.sp
            )
        }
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
            text          = "SELECT SUBJECT",
            fontSize      = 10.sp,
            fontWeight    = FontWeight.Medium,
            color         = ZenithMuted,
            letterSpacing = 1.2.sp,
            modifier      = Modifier.padding(bottom = 8.dp)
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
                onClick     = { if (!timerRunning) onClick() },
                onLongClick = onLongPress
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(ZenithAmber)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text       = label.take(14) + if (label.length > 14) "…" else "",
                fontSize   = 13.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                color      = if (isSelected) ZenithPlatinum else ZenithSilver,
                maxLines   = 1
            )
        }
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
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector        = Icons.Rounded.Add,
                contentDescription = null,
                tint               = ZenithSilver,
                modifier           = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text       = "Add",
                fontSize   = 13.sp,
                fontWeight = FontWeight.Normal,
                color      = ZenithSilver
            )
        }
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

// A slim ring plus text for today versus the goal. Reads as one item to screen readers.
@Composable
private fun GoalStrip(progress: com.example.zenith.domain.goals.GoalProgress) {
    val studiedMin = progress.studiedSeconds / 60
    val goalMin = progress.goalSeconds / 60
    val description = androidx.compose.ui.res.stringResource(
        if (progress.isMet) R.string.goal_strip_a11y_met else R.string.goal_strip_a11y, studiedMin, goalMin
    )
    val ringColor = if (progress.isMet) ZenithEmerald else ZenithAmber

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                width = 3.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
            drawArc(color = ZenithBorderMid, startAngle = 0f, sweepAngle = 360f, useCenter = false, style = stroke)
            drawArc(color = ringColor, startAngle = -90f, sweepAngle = 360f * progress.fraction, useCenter = false, style = stroke)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(
                if (progress.isMet) R.string.goal_strip_met else R.string.goal_strip_progress,
                if (progress.isMet) goalMin else studiedMin,
                goalMin
            ),
            fontSize = 13.sp,
            color = if (progress.isMet) ZenithEmerald else ZenithSilver
        )
    }
}

@Composable
private fun QuickStats(
    todaySeconds: Int,
    weekSeconds: Int,
    currentStreak: Int
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
            icon       = Icons.Rounded.LocalFireDepartment,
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
    icon: ImageVector? = null,
    valueColor: Color = ZenithPlatinum
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .padding(vertical = 14.dp, horizontal = 10.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector        = icon,
                        contentDescription = null,
                        tint               = valueColor,
                        modifier           = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text       = value,
                    fontSize   = 15.sp,
                    fontWeight = FontWeight.Light,
                    color      = valueColor,
                    textAlign  = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text          = label,
                fontSize      = 10.sp,
                color         = ZenithMuted,
                letterSpacing = 0.8.sp,
                textAlign     = TextAlign.Center,
                modifier      = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatLegacyDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) "${hours} h ${minutes} min" else "${minutes} min"
}
