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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import com.example.zenith.ui.util.isExpandedWidth
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.Dp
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

    if (isExpandedWidth()) {
        TabletHome(
            modifier         = modifier,
            timerState       = timerState,
            totalSeconds     = totalSeconds,
            selectedCategory = selectedCategory,
            categories       = categories,
            goalProgress     = goalProgress,
            todaySeconds     = todaySeconds,
            weekSeconds      = weekSeconds,
            currentStreak    = currentStreak,
            onStart          = handleStart,
            onPause          = viewModel::onPause,
            onResume         = viewModel::onResume,
            onStop           = viewModel::onStop,
            onFocus          = { onEnterFocusMode(totalSeconds, timerState) },
            onCategorySelect = viewModel::onCategorySelect,
            onAddClick       = { showAddSheet = true },
            onDeleteRequest  = { categoryToDelete = it }
        )
    } else BoxWithConstraints(modifier = modifier.fillMaxSize().background(ZenithBlack)) {
        val minHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZenithSpacing.gutter)
                .heightIn(min = minHeight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(statusBarHeight + 16.dp))

                // Wordmark top-left, active subject top-right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_zenith_logo_white),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.width(105.dp),
                        contentScale = ContentScale.FillWidth
                    )
                    SubjectBadge(selectedCategory)
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(
                        when (timerState) {
                            TimerState.IDLE    -> R.string.home_status_idle
                            TimerState.RUNNING -> R.string.home_status_running
                            TimerState.PAUSED  -> R.string.home_status_paused
                        }
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = ZenithAmber
                )

                Spacer(modifier = Modifier.height(6.dp))

                TimerSection(totalSeconds = totalSeconds, timerState = timerState)

                Spacer(modifier = Modifier.height(2.dp))

                TimerControls(
                    timerState = timerState,
                    onStart    = handleStart,
                    onPause    = viewModel::onPause,
                    onResume   = viewModel::onResume,
                    onStop     = viewModel::onStop,
                    onFocus    = { onEnterFocusMode(totalSeconds, timerState) }
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoalStrip(progress = goalProgress)
                Spacer(modifier = Modifier.height(12.dp))
                QuickStats(todaySeconds = todaySeconds, weekSeconds = weekSeconds, currentStreak = currentStreak)
                Spacer(modifier = Modifier.height(6.dp))
                CategorySelector(
                    categories       = categories,
                    selectedCategory = selectedCategory,
                    timerRunning     = timerState != TimerState.IDLE,
                    onCategorySelect = viewModel::onCategorySelect,
                    onAddClick       = { showAddSheet = true },
                    onDeleteRequest  = { categoryToDelete = it }
                )
            }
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
private fun SubjectBadge(name: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(36.dp)
            .clip(ShapePill)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapePill)
            .padding(horizontal = 14.dp)
    ) {
        Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = ZenithAmber, modifier = Modifier.size(14.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = ZenithSilver,
            maxLines = 1,
            modifier = Modifier.widthIn(max = 140.dp)
        )
    }
}

// The aura keeps its particles around the digits.
@Composable
private fun TimerSection(totalSeconds: Int, timerState: TimerState, stage: Dp = 300.dp, digits: Int = 60) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxWidth().height(stage)
    ) {
        TimerAura(modifier = Modifier.fillMaxSize(), timerState = timerState, size = stage)
        TimerDisplay(totalSeconds = totalSeconds, fontSize = digits, color = ZenithPlatinum, fontWeight = FontWeight.ExtraLight)
    }
}

@Composable
private fun TimerControls(
    timerState: TimerState,
    onStart:    () -> Unit,
    onPause:    () -> Unit,
    onResume:   () -> Unit,
    onStop:     () -> Unit,
    onFocus:    () -> Unit,
    large:      Boolean = false
) {
    val small = if (large) 52.dp else 48.dp
    val big = if (large) 76.dp else 72.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (large) 22.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (timerState) {
            TimerState.IDLE -> RoundControl(
                icon = Icons.Rounded.PlayArrow, label = stringResource(R.string.home_start),
                size = big, style = RoundControlStyle.Primary, onClick = onStart
            )
            else -> {
                RoundControl(
                    icon = Icons.Rounded.FitScreen, label = stringResource(R.string.home_focus_mode),
                    size = small, style = RoundControlStyle.Secondary, onClick = onFocus,
                    enabled = timerState == TimerState.RUNNING
                )
                if (timerState == TimerState.RUNNING) {
                    RoundControl(
                        icon = Icons.Rounded.Pause, label = stringResource(R.string.home_pause),
                        size = big, style = RoundControlStyle.Primary, onClick = onPause
                    )
                } else {
                    RoundControl(
                        icon = Icons.Rounded.PlayArrow, label = stringResource(R.string.home_resume),
                        size = big, style = RoundControlStyle.Primary, onClick = onResume
                    )
                }
                RoundControl(
                    icon = Icons.Rounded.Stop, label = stringResource(R.string.home_stop),
                    size = small, style = RoundControlStyle.Destructive, onClick = onStop
                )
            }
        }
    }
}

private enum class RoundControlStyle { Primary, Secondary, Destructive }

@Composable
private fun RoundControl(
    icon: ImageVector,
    label: String,
    size: Dp,
    style: RoundControlStyle,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val tint = when (style) {
        RoundControlStyle.Primary -> ZenithBlack
        RoundControlStyle.Secondary -> ZenithSilver
        RoundControlStyle.Destructive -> ZenithRose
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .alpha(if (enabled) 1f else 0.38f)
            .clip(CircleShape)
            .then(
                when (style) {
                    RoundControlStyle.Primary -> Modifier.background(ZenithPlatinum, CircleShape)
                    RoundControlStyle.Secondary -> Modifier.border(1.dp, ZenithBorderMid, CircleShape)
                    RoundControlStyle.Destructive -> Modifier.border(1.dp, ZenithRose.copy(alpha = 0.55f), CircleShape)
                }
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (size > 60.dp) 30.dp else 22.dp))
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
    LazyRow(modifier = Modifier.fillMaxWidth()) {
        items(items = categories, key = { it.id }) { category ->
            CategoryChip(
                label       = category.name,
                isSelected  = category.name == selectedCategory,
                locked      = timerRunning,
                onClick     = { onCategorySelect(category.name) },
                onLongPress = { onDeleteRequest(category) }
            )
        }
        item { AddCategoryChip(onClick = onAddClick, enabled = !timerRunning) }
    }
}

// 36 dp pill inside a 48 dp tap area. Long press asks to delete the subject.
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CategoryChip(
    label: String,
    isSelected: Boolean,
    locked: Boolean,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .alpha(if (locked) 0.45f else 1f)
            .minimumInteractiveComponentSize()
            .combinedClickable(
                role = Role.Tab,
                onClick = { if (!locked) onClick() },
                onLongClick = onLongPress
            )
            .semantics { selected = isSelected }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(36.dp)
                .clip(ShapePill)
                .background(if (isSelected) ZenithPlatinum else Color.Transparent, ShapePill)
                .then(if (isSelected) Modifier else Modifier.border(1.dp, ZenithBorderMid, ShapePill))
                .padding(horizontal = ZenithSpacing.lg)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (isSelected) ZenithBlack else ZenithSilver,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AddCategoryChip(onClick: () -> Unit, enabled: Boolean) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(ShapePill)
                .border(1.dp, ZenithBorderMid, ShapePill)
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = stringResource(R.string.home_add_subject),
                tint = ZenithSilver,
                modifier = Modifier.size(18.dp)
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
        title = { Text(stringResource(R.string.home_delete_subject_title, categoryName), style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                stringResource(if (isDefault) R.string.home_delete_subject_default else R.string.home_delete_subject_custom),
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.home_delete), color = ZenithRose, fontWeight = FontWeight.Medium)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = ZenithSilver) }
        }
    )
}

// A slim ring plus text for today versus the goal. Reads as one item to screen readers.
@Composable
private fun GoalStrip(progress: com.example.zenith.domain.goals.GoalProgress) {
    val studiedMin = progress.studiedSeconds / 60
    val goalMin = progress.goalSeconds / 60
    val description = stringResource(
        if (progress.isMet) R.string.goal_strip_a11y_met else R.string.goal_strip_a11y, studiedMin, goalMin
    )
    val ringColor = if (progress.isMet) ZenithEmerald else ZenithAmber

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ShapeMedium)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(28.dp)) {
            val stroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
            val inset = 1.75.dp.toPx()
            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
            val topLeft = Offset(inset, inset)
            drawArc(ZenithBorderMid, 0f, 360f, false, topLeft, arcSize, style = stroke)
            drawArc(ringColor, -90f, 360f * progress.fraction, false, topLeft, arcSize, style = stroke)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = stringResource(
                if (progress.isMet) R.string.goal_strip_met else R.string.goal_strip_progress,
                if (progress.isMet) goalMin else studiedMin,
                goalMin
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = if (progress.isMet) ZenithEmerald else ZenithSilver,
            modifier = Modifier.weight(1f)
        )
        if (!progress.isMet) {
            Text(
                text = stringResource(R.string.home_goal_to_go, (goalMin - studiedMin).coerceAtLeast(0)),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithMuted
            )
        }
    }
}

@Composable
private fun QuickStats(todaySeconds: Int, weekSeconds: Int, currentStreak: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard(stringResource(R.string.home_stat_today), formatSeconds(todaySeconds), Modifier.weight(1f))
        StatCard(stringResource(R.string.home_stat_week), formatSeconds(weekSeconds), Modifier.weight(1f))
        StatCard(
            label = stringResource(R.string.home_stat_streak),
            value = pluralStringResource(R.plurals.home_streak_days, currentStreak, currentStreak),
            modifier = Modifier.weight(1f),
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
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = modifier
            .clip(ShapeMedium)
            .background(ZenithSurface)
            .border(1.dp, ZenithBorderSubtle, ShapeMedium)
            .padding(vertical = 14.dp, horizontal = 8.dp)
            .semantics(mergeDescendants = true) {}
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Light),
            color = valueColor,
            textAlign = TextAlign.Center
        )
        Text(label, style = MaterialTheme.typography.bodySmall, color = ZenithMuted, textAlign = TextAlign.Center)
    }
}

// Tablets and landscape: the timer takes the stage, the numbers for the day sit in a side panel.
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TabletHome(
    modifier: Modifier,
    timerState: TimerState,
    totalSeconds: Int,
    selectedCategory: String,
    categories: List<Category>,
    goalProgress: com.example.zenith.domain.goals.GoalProgress,
    todaySeconds: Int,
    weekSeconds: Int,
    currentStreak: Int,
    onStart: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onFocus: () -> Unit,
    onCategorySelect: (String) -> Unit,
    onAddClick: () -> Unit,
    onDeleteRequest: (Category) -> Unit
) {
    Row(modifier = modifier.fillMaxSize().background(ZenithBlack).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically)
        ) {
            Text(
                text = stringResource(
                    when (timerState) {
                        TimerState.IDLE    -> R.string.home_status_idle
                        TimerState.RUNNING -> R.string.home_status_running
                        TimerState.PAUSED  -> R.string.home_status_paused
                    }
                ) + " · " + selectedCategory.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 3.sp),
                color = ZenithAmber
            )
            TimerSection(totalSeconds = totalSeconds, timerState = timerState, stage = 380.dp, digits = 68)
            TimerControls(
                timerState = timerState,
                onStart = onStart, onPause = onPause, onResume = onResume, onStop = onStop, onFocus = onFocus,
                large = true
            )
        }

        Column(
            modifier = Modifier
                .width(320.dp)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(start = 8.dp, end = 32.dp, top = 32.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            GoalCard(goalProgress)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard(stringResource(R.string.home_stat_today), formatSeconds(todaySeconds), Modifier.weight(1f))
                StatCard(stringResource(R.string.home_stat_week), formatSeconds(weekSeconds), Modifier.weight(1f))
            }
            StatCard(
                label = stringResource(R.string.home_stat_streak),
                value = pluralStringResource(R.plurals.home_streak_days, currentStreak, currentStreak),
                modifier = Modifier.fillMaxWidth(),
                valueColor = ZenithAmber
            )
            Text(
                text = stringResource(
                    if (timerState == TimerState.IDLE) R.string.home_subject_label else R.string.home_subject_label_locked
                ),
                style = MaterialTheme.typography.labelMedium,
                color = ZenithMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
            FlowRow {
                categories.forEach { category ->
                    CategoryChip(
                        label       = category.name,
                        isSelected  = category.name == selectedCategory,
                        locked      = timerState != TimerState.IDLE,
                        onClick     = { onCategorySelect(category.name) },
                        onLongPress = { onDeleteRequest(category) }
                    )
                }
                AddCategoryChip(onClick = onAddClick, enabled = timerState == TimerState.IDLE)
            }
        }
    }
}

// Bigger goal ring with the numbers beside it.
@Composable
private fun GoalCard(progress: com.example.zenith.domain.goals.GoalProgress) {
    val studiedMin = progress.studiedSeconds / 60
    val goalMin = progress.goalSeconds / 60
    val description = stringResource(
        if (progress.isMet) R.string.goal_strip_a11y_met else R.string.goal_strip_a11y, studiedMin, goalMin
    )
    val ringColor = if (progress.isMet) ZenithEmerald else ZenithAmber
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, shape)
            .padding(20.dp)
            .semantics(mergeDescendants = true) { contentDescription = description }
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.size(72.dp)) {
            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            val inset = 3.5.dp.toPx()
            val arcSize = Size(size.width - 2 * inset, size.height - 2 * inset)
            val topLeft = Offset(inset, inset)
            drawArc(ZenithBorderMid, 0f, 360f, false, topLeft, arcSize, style = stroke)
            drawArc(ringColor, -90f, 360f * progress.fraction, false, topLeft, arcSize, style = stroke)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.home_goal_big, studiedMin, goalMin),
                style = MaterialTheme.typography.headlineSmall,
                color = ZenithPlatinum
            )
            Text(
                text = if (progress.isMet) stringResource(R.string.home_goal_reached)
                else stringResource(R.string.home_goal_caption, (goalMin - studiedMin).coerceAtLeast(0)),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithSilver
            )
        }
    }
}

private fun formatLegacyDuration(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    return if (hours > 0) "${hours} h ${minutes} min" else "${minutes} min"
}
