package com.example.zenith.ui.screens.home

import com.example.zenith.domain.onboarding.TourTarget
import com.example.zenith.ui.components.tour.tourTarget
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.zenith.ui.components.GoalSetupSheet
import com.example.zenith.ui.components.SavedBanner
import com.example.zenith.ui.components.bannerCountdownRuns
import com.example.zenith.ui.components.pressScale
import com.example.zenith.ui.util.ZenithHaptic
import com.example.zenith.ui.util.rememberHaptics
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import com.example.zenith.domain.goals.GoalCrossing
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
    // The notification permission is asked once: on onboarding page 4, or here on the first Start
    // for people who skipped onboarding. An answer either way is never re-asked.
    val notificationAsked by viewModel.notificationAsked.collectAsStateWithLifecycle()
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { viewModel.markNotificationAsked() }

    val handleStart = {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU && !notificationAsked) {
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
        // Same surface and colours as the app's other dialogs.
        AlertDialog(
            onDismissRequest = viewModel::dismissNotice,
            containerColor = ZenithSurface,
            titleContentColor = ZenithPlatinum,
            textContentColor = ZenithSilver,
            title = { Text(context.getString(R.string.notice_interrupted_title), style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    style = MaterialTheme.typography.bodyMedium,
                    text =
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
                    Text(context.getString(R.string.notice_ok), color = ZenithPlatinum, fontWeight = FontWeight.Medium)
                }
            }
        )
    }

    // Once per account, after its first sign-in: pick a daily goal (dismissing keeps the default).
    val showGoalSetup by viewModel.showGoalSetup.collectAsStateWithLifecycle()
    if (showGoalSetup) {
        GoalSetupSheet(
            initialMinutes = com.example.zenith.domain.goals.DailyGoalLimits.DEFAULT_MINUTES,
            onConfirm = viewModel::chooseGoal
        )
    }

    // An achievement unlocked since this account was last here: celebrate it once. Waits while
    // the goal sheet is up so the two never stack.
    val unlock by viewModel.unlockToShow.collectAsStateWithLifecycle()
    unlock?.takeIf { !showGoalSetup }?.let { achievement ->
        com.example.zenith.ui.components.UnlockDialog(
            achievement = achievement,
            onDismiss = { viewModel.acknowledgeUnlock(achievement.id) }
        )
    }

    // Right after a session is saved: a banner with "Add note" (the session is already stored).
    // Untouched for 4 s, the banner leaves and the note is skipped. It lives on pendingNote in the
    // ViewModel, so it survives rotation.
    val pendingNote by viewModel.pendingNote.collectAsStateWithLifecycle()
    var noteSheetOpen by rememberSaveable { mutableStateOf(false) }
    // The countdown pauses while the unlock dialog or goal sheet covers the banner.
    val bannerCovered = unlock != null || showGoalSetup
    LaunchedEffect(pendingNote?.clientSessionId, noteSheetOpen, bannerCovered) {
        if (bannerCountdownRuns(pendingNote != null, noteSheetOpen, bannerCovered)) {
            kotlinx.coroutines.delay(4000)
            viewModel.skipNote()
        }
    }
    LaunchedEffect(pendingNote) { if (pendingNote == null) noteSheetOpen = false }
    pendingNote?.takeIf { noteSheetOpen }?.let { pending ->
        NoteSheet(
            title = context.getString(R.string.note_after_title, pending.seconds / 60),
            hint = context.getString(R.string.note_hint),
            confirmLabel = context.getString(R.string.note_save),
            dismissLabel = context.getString(R.string.note_skip),
            onConfirm = { text -> noteSheetOpen = false; viewModel.saveNote(text) },
            onDismiss = { noteSheetOpen = false; viewModel.skipNote() }
        )
    }

    // Haptics: a firm buzz to start and on save, a light tick to pause or resume.
    val haptics = rememberHaptics()
    val onStartWithFeedback = { haptics(ZenithHaptic.Confirm); handleStart() }
    val onPauseWithFeedback = { haptics(ZenithHaptic.Tick); viewModel.onPause() }
    val onResumeWithFeedback = { haptics(ZenithHaptic.Tick); viewModel.onResume() }
    val onStopWithFeedback = { haptics(ZenithHaptic.Confirm); viewModel.onStop() }

    Box(modifier = modifier.fillMaxSize()) {
    if (isExpandedWidth()) {
        TabletHome(
            modifier         = Modifier,
            timerState       = timerState,
            totalSeconds     = totalSeconds,
            selectedCategory = selectedCategory,
            categories       = categories,
            goalProgress     = goalProgress,
            todaySeconds     = todaySeconds,
            weekSeconds      = weekSeconds,
            currentStreak    = currentStreak,
            onStart          = onStartWithFeedback,
            onPause          = onPauseWithFeedback,
            onResume         = onResumeWithFeedback,
            onStop           = onStopWithFeedback,
            onFocus          = { onEnterFocusMode(totalSeconds, timerState) },
            onCategorySelect = viewModel::onCategorySelect,
            onAddClick       = { showAddSheet = true },
            onDeleteRequest  = { categoryToDelete = it }
        )
    } else BoxWithConstraints(modifier = Modifier.fillMaxSize().background(ZenithBlack)) {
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

                StatusLabel(timerState)

                Spacer(modifier = Modifier.height(6.dp))

                TimerSection(totalSeconds = totalSeconds, timerState = timerState)

                Spacer(modifier = Modifier.height(2.dp))

                TimerControls(
                    timerState = timerState,
                    onStart    = onStartWithFeedback,
                    onPause    = onPauseWithFeedback,
                    onResume   = onResumeWithFeedback,
                    onStop     = onStopWithFeedback,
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

    SavedBanner(
        visible = pendingNote != null && !noteSheetOpen,
        minutes = (pendingNote?.seconds ?: 0) / 60,
        subject = selectedCategory,
        onAddNote = { noteSheetOpen = true },
        modifier = Modifier.align(Alignment.TopCenter)
    )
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
        TimerDisplay(
            totalSeconds = totalSeconds, fontSize = digits, color = ZenithPlatinum,
            fontWeight = FontWeight.ExtraLight, paused = timerState == TimerState.PAUSED
        )
    }
}

// READY / ACTIVE / PAUSED, cross-fading as the timer changes state.
@Composable
private fun StatusLabel(timerState: TimerState) {
    AnimatedContent(
        targetState = timerState,
        transitionSpec = {
            fadeIn(tween(ZenithMotion.QUICK)) + slideInVertically(tween(ZenithMotion.QUICK)) { -it / 3 } togetherWith
                fadeOut(tween(ZenithMotion.QUICK))
        },
        label = "statusLabel"
    ) { state ->
        Text(
            text = stringResource(
                when (state) {
                    TimerState.IDLE    -> R.string.home_status_idle
                    TimerState.RUNNING -> R.string.home_status_running
                    TimerState.PAUSED  -> R.string.home_status_paused
                }
            ),
            style = MaterialTheme.typography.labelMedium,
            color = ZenithAmber
        )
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
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    // Starting pops the side buttons out of the main one; stopping folds them back in.
    AnimatedContent(
        targetState = timerState == TimerState.IDLE,
        transitionSpec = {
            if (reduced) fadeIn(tween(ZenithMotion.QUICK)) togetherWith fadeOut(tween(ZenithMotion.QUICK))
            else (fadeIn(tween(ZenithMotion.QUICK)) + scaleIn(ZenithMotion.springSoft(), initialScale = 0.6f)) togetherWith
                fadeOut(tween(ZenithMotion.INSTANT))
        },
        contentAlignment = Alignment.Center,
        label = "timerControls"
    ) { idle ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (large) 22.dp else 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (idle) {
                RoundControl(
                    icon = Icons.Rounded.PlayArrow, label = stringResource(R.string.home_start),
                    size = big, style = RoundControlStyle.Primary, onClick = onStart,
                    modifier = Modifier.tourTarget(TourTarget.START)
                )
            } else {
                RoundControl(
                    icon = Icons.Rounded.FitScreen, label = stringResource(R.string.home_focus_mode),
                    size = small, style = RoundControlStyle.Secondary, onClick = onFocus,
                    enabled = timerState == TimerState.RUNNING
                )
                // Pause and play swap with a quick cross-fade inside the same button.
                val running = timerState == TimerState.RUNNING
                RoundControl(
                    icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    label = stringResource(if (running) R.string.home_pause else R.string.home_resume),
                    size = big, style = RoundControlStyle.Primary,
                    onClick = if (running) onPause else onResume
                )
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
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val tint = when (style) {
        RoundControlStyle.Primary -> ZenithBlack
        RoundControlStyle.Secondary -> ZenithSilver
        RoundControlStyle.Destructive -> ZenithRose
    }
    val source = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(source)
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
            .clickable(interactionSource = source, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
    ) {
        Crossfade(targetState = icon, animationSpec = tween(ZenithMotion.QUICK), label = "controlIcon") { shown ->
            Icon(shown, contentDescription = null, tint = tint, modifier = Modifier.size(if (size > 60.dp) 30.dp else 22.dp))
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
    LazyRow(modifier = Modifier.fillMaxWidth().tourTarget(TourTarget.SUBJECTS)) {
        itemsIndexed(items = categories, key = { _, it -> it.id }) { index, category ->
            CategoryChip(
                modifier    = if (index == 0) Modifier.tourTarget(TourTarget.FIRST_SUBJECT) else Modifier,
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
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = rememberHaptics()
    val fill by androidx.compose.animation.animateColorAsState(
        if (isSelected) ZenithPlatinum else Color.Transparent, tween(ZenithMotion.QUICK), label = "chipFill"
    )
    val textColor by androidx.compose.animation.animateColorAsState(
        if (isSelected) ZenithBlack else ZenithSilver, tween(ZenithMotion.QUICK), label = "chipText"
    )
    val dim by animateFloatAsState(if (locked) 0.45f else 1f, tween(ZenithMotion.STANDARD), label = "chipDim")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .alpha(dim)
            .minimumInteractiveComponentSize()
            .combinedClickable(
                role = Role.Tab,
                onClick = {
                    if (!locked) {
                        if (!isSelected) haptics(ZenithHaptic.Tick)
                        onClick()
                    }
                },
                onLongClick = {
                    haptics(ZenithHaptic.LongPress)
                    onLongPress()
                }
            )
            .semantics { selected = isSelected }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(36.dp)
                .clip(ShapePill)
                .background(fill, ShapePill)
                .then(if (isSelected) Modifier else Modifier.border(1.dp, ZenithBorderMid, ShapePill))
                .padding(horizontal = ZenithSpacing.lg)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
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
    val ring = animatedGoalRing(progress)
    val ringColor = ring.color

    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = ring.pulse; scaleY = ring.pulse }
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
            drawArc(ringColor, -90f, 360f * ring.fraction, false, topLeft, arcSize, style = stroke)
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

// The goal ring's animated state: the arc fills (900 ms), turns emerald when met, and gives one
// soft pulse plus a double tick at the moment studying carries today across the goal.
private class GoalRingState(val fraction: Float, val color: Color, val pulse: Float)

@Composable
private fun animatedGoalRing(progress: com.example.zenith.domain.goals.GoalProgress): GoalRingState {
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val haptics = rememberHaptics()
    val fraction by animateFloatAsState(
        progress.fraction, if (reduced) tween(0) else tween(900, easing = ZenithMotion.Emphasized), label = "goalFraction"
    )
    val color by androidx.compose.animation.animateColorAsState(
        if (progress.isMet) ZenithEmerald else ZenithAmber, tween(400), label = "goalColor"
    )
    val pulse = remember { Animatable(1f) }
    var previous by remember { mutableStateOf<com.example.zenith.domain.goals.GoalProgress?>(null) }
    LaunchedEffect(progress) {
        if (GoalCrossing.justMet(previous, progress)) {
            haptics(ZenithHaptic.Tick)
            if (!reduced) {
                pulse.animateTo(1.04f, tween(160))
                haptics(ZenithHaptic.Tick)
                pulse.animateTo(1f, ZenithMotion.springSoft())
            } else {
                haptics(ZenithHaptic.Tick)
            }
        }
        previous = progress
    }
    return GoalRingState(fraction, color, pulse.value)
}

@Composable
private fun QuickStats(todaySeconds: Int, weekSeconds: Int, currentStreak: Int) {
    // Today counts up when a session is saved.
    val reduced = LocalMotionPolicy.current == MotionPolicy.Reduced
    val shownToday by animateIntAsState(
        todaySeconds, if (reduced) tween(0) else tween(ZenithMotion.DATA, easing = ZenithMotion.Emphasized), label = "todayCount"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard(stringResource(R.string.home_stat_today), formatSeconds(shownToday), Modifier.weight(1f))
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
    val ring = animatedGoalRing(progress)
    val ringColor = ring.color
    val shape = RoundedCornerShape(22.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier
            .graphicsLayer { scaleX = ring.pulse; scaleY = ring.pulse }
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
            drawArc(ringColor, -90f, 360f * ring.fraction, false, topLeft, arcSize, style = stroke)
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
