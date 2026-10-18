package com.example.zenith.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.data.repository.EditResult
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.history.HistoryDay
import com.example.zenith.domain.history.HistoryGrouping
import com.example.zenith.domain.history.LoggedSession
import com.example.zenith.ui.components.NoteSheet
import com.example.zenith.ui.components.ZenithButton
import com.example.zenith.ui.components.ZenithButtonStyle
import com.example.zenith.ui.components.ZenithChip
import com.example.zenith.ui.components.ZenithSheet
import com.example.zenith.ui.theme.*
import com.example.zenith.ui.util.isExpandedWidth
import com.example.zenith.viewmodel.HistoryViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Session history: every saved session grouped by day, newest first, filterable by subject.
//
//   Phone:  one list. Tap a session for its actions; swipe it left to delete.
//   Tablet: list on the left, the selected session on the right (subject, note, delete).
//
// Delete is undoable from the snackbar.
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val pendingUndo by viewModel.pendingUndo.collectAsStateWithLifecycle()
    val today by viewModel.today.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val expanded = isExpandedWidth()

    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedKey by rememberSaveable { mutableStateOf<String?>(null) }
    var actionsFor by remember { mutableStateOf<LoggedSession?>(null) }
    var editingNote by remember { mutableStateOf<LoggedSession?>(null) }
    val snackbar = remember { SnackbarHostState() }

    val visibleDays = remember(days, filter) { HistoryGrouping.filterByCategory(days, filter) }

    // Show "Session deleted · Undo" for each delete. Dismissing it without Undo makes it final.
    LaunchedEffect(pendingUndo) {
        if (pendingUndo != null) {
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.history_deleted),
                actionLabel = context.getString(R.string.history_undo),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undo() else viewModel.commitDelete()
        }
    }

    val onEditResult: (EditResult) -> Unit = { result ->
        if (result != EditResult.Success) {
            android.widget.Toast.makeText(context, R.string.history_edit_failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(ZenithBlack)) {
        if (expanded) {
            val sessions = visibleDays.flatMap { it.sessions }
            val selected = sessions.firstOrNull { it.key == selectedKey } ?: sessions.firstOrNull()
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .width(360.dp)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
                        .padding(start = 28.dp, end = 20.dp, top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryTitle(onBack = null)
                    SubjectFilter(categories.map { it.name }, filter, onFilter = { filter = it })
                    HistoryList(
                        days = visibleDays,
                        today = today,
                        compactHeader = false,
                        selectedKey = selected?.key,
                        swipeToDelete = false,
                        onOpen = { selectedKey = it.key },
                        onDelete = viewModel::delete,
                        isEmptyAll = days.isEmpty(),
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(ZenithBorderSubtle))
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (selected != null) {
                        SessionDetail(
                            session = selected,
                            categoryNames = categories.map { it.name },
                            onCategory = { name -> viewModel.editCategory(selected, name, onEditResult) },
                            onSaveNote = { text -> viewModel.editNote(selected, text, onEditResult) },
                            onDelete = { viewModel.delete(selected) },
                            modifier = Modifier.widthIn(max = 640.dp)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 4.dp)
                    .padding(horizontal = ZenithSpacing.gutter),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryTitle(onBack = onBack)
                SubjectFilter(categories.map { it.name }, filter, onFilter = { filter = it })
                HistoryList(
                    days = visibleDays,
                    today = today,
                    compactHeader = true,
                    selectedKey = null,
                    swipeToDelete = true,
                    onOpen = { actionsFor = it },
                    onDelete = viewModel::delete,
                    isEmptyAll = days.isEmpty(),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = ZenithSpacing.gutter)
                .padding(bottom = if (expanded) 24.dp else 100.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = ZenithContainerHigh,
                contentColor = ZenithPlatinum,
                actionColor = ZenithAmber,
                shape = ShapeMedium
            )
        }
    }

    actionsFor?.let { session ->
        SessionActionsSheet(
            session = session,
            categoryNames = categories.map { it.name },
            onDismiss = { actionsFor = null },
            onCategory = { name ->
                actionsFor = null
                viewModel.editCategory(session, name, onEditResult)
            },
            onEditNote = {
                actionsFor = null
                editingNote = session
            },
            onDelete = {
                actionsFor = null
                viewModel.delete(session)
            }
        )
    }

    editingNote?.let { session ->
        NoteSheet(
            title = stringResource(R.string.history_note_title),
            hint = stringResource(R.string.note_hint),
            confirmLabel = stringResource(R.string.history_note_save),
            dismissLabel = stringResource(R.string.action_cancel),
            initialText = session.note,
            onConfirm = { text ->
                editingNote = null
                viewModel.editNote(session, text, onEditResult)
            },
            onDismiss = { editingNote = null }
        )
    }
}

@Composable
private fun HistoryTitle(onBack: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = ZenithSpacing.minTouchTarget)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-8).dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.history_back),
                    tint = ZenithPlatinum
                )
            }
            Spacer(Modifier.width((-4).dp))
        }
        Text(
            text = stringResource(R.string.history_title),
            style = MaterialTheme.typography.headlineSmall,
            color = ZenithPlatinum
        )
    }
}

@Composable
private fun SubjectFilter(names: List<String>, selected: String?, onFilter: (String?) -> Unit) {
    LazyRow(modifier = Modifier.fillMaxWidth()) {
        item {
            ZenithChip(
                text = stringResource(R.string.history_filter_all),
                selected = selected == null,
                onClick = { onFilter(null) }
            )
        }
        items(names) { name ->
            ZenithChip(text = name, selected = selected == name, onClick = { onFilter(name) })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryList(
    days: List<HistoryDay>,
    today: LocalDate,
    compactHeader: Boolean,
    selectedKey: String?,
    swipeToDelete: Boolean,
    onOpen: (LoggedSession) -> Unit,
    onDelete: (LoggedSession) -> Unit,
    isEmptyAll: Boolean,
    modifier: Modifier = Modifier
) {
    if (days.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(if (isEmptyAll) R.string.history_empty else R.string.history_empty_filter),
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithMuted
            )
        }
        return
    }
    LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        days.forEach { day ->
            item(key = "day-${day.date}") { DayHeader(day, today, compactHeader) }
            items(day.sessions, key = { it.key }) { session ->
                if (swipeToDelete) {
                    SwipeableSessionRow(session, onOpen = { onOpen(session) }, onDelete = { onDelete(session) })
                } else {
                    SessionRow(session, selected = session.key == selectedKey, onClick = { onOpen(session) })
                }
            }
        }
        item { Spacer(Modifier.height(if (swipeToDelete) 100.dp else 24.dp)) }
    }
}

@Composable
private fun DayHeader(day: HistoryDay, today: LocalDate, compact: Boolean) {
    val date = runCatching { LocalDate.parse(day.date) }.getOrNull()
    val label = when (date) {
        today -> stringResource(R.string.history_today)
        today.minusDays(1) -> stringResource(R.string.history_yesterday)
        null -> day.date
        else -> date.format(DAY_FORMAT).uppercase()
    }
    val total = formatDuration(day.totalSeconds)
    if (compact) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
            Text(total, style = MaterialTheme.typography.bodySmall, color = ZenithMuted)
        }
    } else {
        Text(
            text = "$label · $total",
            style = MaterialTheme.typography.labelMedium,
            color = ZenithMuted,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun SessionRow(session: LoggedSession, selected: Boolean, onClick: () -> Unit) {
    val borderColor = if (selected) ZenithAmber.copy(alpha = 0.45f) else ZenithBorderSubtle
    val fill = if (selected) Color.White.copy(alpha = 0.10f) else ZenithSurfaceVar
    SessionCard(
        session = session,
        modifier = Modifier
            .clip(ShapeLarge18)
            .background(fill)
            .border(1.dp, borderColor, ShapeLarge18)
            .clickable(onClick = onClick)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableSessionRow(session: LoggedSession, onOpen: () -> Unit, onDelete: () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else false
        }
    )
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        modifier = Modifier.clip(ShapeLarge18),
        backgroundContent = {
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxSize().background(ZenithRose.copy(alpha = 0.18f)).padding(end = 24.dp)
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = ZenithRose)
            }
        }
    ) {
        SessionCard(
            session = session,
            modifier = Modifier
                .background(ZenithSurfaceVar)
                .border(1.dp, ZenithBorderSubtle, ShapeLarge18)
                .clickable(onClick = onOpen)
        )
    }
}

@Composable
private fun SessionCard(session: LoggedSession, modifier: Modifier = Modifier) {
    val zone = remember(session.key) {
        runCatching { ZoneId.of(session.first.zoneId) }.getOrDefault(ZoneId.systemDefault())
    }
    val start = Instant.ofEpochMilli(session.startTime).atZone(zone)
    val end = Instant.ofEpochMilli(session.endTime).atZone(zone)
    val crossesMidnight = start.toLocalDate() != end.toLocalDate()
    val times = "${start.format(TIME_FORMAT)} – ${end.format(TIME_FORMAT)}"

    Column(modifier = modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(session.category, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ZenithPlatinum)
            Text(formatDuration(session.totalSeconds), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Light), color = ZenithPlatinum)
        }
        Text(
            text = if (crossesMidnight) stringResource(R.string.history_times_midnight, times) else times,
            style = MaterialTheme.typography.bodyMedium,
            color = ZenithSilver
        )
        if (session.note.isNotBlank()) {
            Text(
                text = session.note,
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (session.interrupted) {
            Text(
                text = stringResource(R.string.history_interrupted),
                style = MaterialTheme.typography.bodySmall,
                color = ZenithAmber
            )
        }
    }
}

// ── Tablet detail pane ───────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionDetail(
    session: LoggedSession,
    categoryNames: List<String>,
    onCategory: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var note by remember(session.key, session.note) { mutableStateOf(session.note) }
    val limit = StudyRepository.MAX_NOTE_LENGTH
    val zone = remember(session.key) {
        runCatching { ZoneId.of(session.first.zoneId) }.getOrDefault(ZoneId.systemDefault())
    }
    val start = Instant.ofEpochMilli(session.startTime).atZone(zone)
    val end = Instant.ofEpochMilli(session.endTime).atZone(zone)

    Column(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End))
            .verticalScroll(rememberScrollState())
            .padding(start = 40.dp, end = 48.dp, top = 40.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.history_detail_session), style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
            Text(
                text = formatDuration(session.totalSeconds),
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraLight),
                color = ZenithPlatinum
            )
            Text(
                text = "${start.format(DAY_FORMAT)} · ${start.format(TIME_FORMAT)} – ${end.format(TIME_FORMAT)}",
                style = MaterialTheme.typography.bodyMedium,
                color = ZenithSilver
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.history_detail_subject), style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                categoryNames.forEach { name ->
                    ZenithChip(
                        text = name,
                        selected = name == session.category,
                        onClick = { if (name != session.category) onCategory(name) }
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.history_detail_note), style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= limit) note = it },
                placeholder = { Text(stringResource(R.string.note_hint), color = ZenithMuted) },
                minLines = 4,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZenithPlatinum.copy(alpha = 0.5f),
                    unfocusedBorderColor = ZenithBorderMid,
                    focusedContainerColor = ZenithSurface,
                    unfocusedContainerColor = ZenithSurface,
                    focusedTextColor = ZenithPlatinum,
                    unfocusedTextColor = ZenithPlatinum,
                    cursorColor = ZenithPlatinum
                ),
                shape = ShapeMedium
            )
            Text(
                text = "${note.length} / $limit",
                style = MaterialTheme.typography.bodySmall,
                color = if (note.length >= limit) ZenithAmber else ZenithMuted,
                modifier = Modifier.align(Alignment.End)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ZenithButton(
                text = stringResource(R.string.history_save_note),
                onClick = { onSaveNote(note) },
                enabled = note != session.note
            )
            ZenithButton(
                text = stringResource(R.string.history_delete),
                onClick = onDelete,
                style = ZenithButtonStyle.Destructive
            )
        }
    }
}

// ── Phone actions sheet ──────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionActionsSheet(
    session: LoggedSession,
    categoryNames: List<String>,
    onDismiss: () -> Unit,
    onCategory: (String) -> Unit,
    onEditNote: () -> Unit,
    onDelete: () -> Unit
) {
    ZenithSheet(
        title = stringResource(R.string.history_actions_title, session.category, formatDuration(session.totalSeconds)),
        onDismiss = onDismiss
    ) {
        Text(stringResource(R.string.history_change_category), style = MaterialTheme.typography.labelMedium, color = ZenithMuted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
            categoryNames.forEach { name ->
                ZenithChip(
                    text = name,
                    selected = name == session.category,
                    onClick = { if (name != session.category) onCategory(name) }
                )
            }
        }
        ZenithButton(
            text = stringResource(if (session.note.isBlank()) R.string.history_add_note else R.string.history_edit_note),
            onClick = onEditNote,
            style = ZenithButtonStyle.Secondary,
            modifier = Modifier.fillMaxWidth()
        )
        ZenithButton(
            text = stringResource(R.string.history_delete),
            onClick = onDelete,
            style = ZenithButtonStyle.Destructive,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun formatDuration(seconds: Int): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> stringResource(R.string.history_duration_hm, h, m)
        m > 0 -> stringResource(R.string.history_duration_m, m)
        else -> stringResource(R.string.history_duration_s, seconds)
    }
}

private val ShapeLarge18 = androidx.compose.foundation.shape.RoundedCornerShape(18.dp)
private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
