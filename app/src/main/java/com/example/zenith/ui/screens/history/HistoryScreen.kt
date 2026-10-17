package com.example.zenith.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.zenith.R
import com.example.zenith.data.repository.EditResult
import com.example.zenith.domain.history.HistoryDay
import com.example.zenith.domain.history.LoggedSession
import com.example.zenith.ui.components.NoteSheet
import com.example.zenith.ui.theme.ZenithAmber
import com.example.zenith.ui.theme.ZenithBlack
import com.example.zenith.ui.theme.ZenithBorderMid
import com.example.zenith.ui.theme.ZenithBorderSubtle
import com.example.zenith.ui.theme.ZenithMuted
import com.example.zenith.ui.theme.ZenithPlatinum
import com.example.zenith.ui.theme.ZenithRose
import com.example.zenith.ui.theme.ZenithSilver
import com.example.zenith.ui.theme.ZenithSurface
import com.example.zenith.ui.theme.ZenithSurfaceVar
import com.example.zenith.viewmodel.HistoryViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// Session history: every saved session grouped by day, newest first. Tapping a session opens its
// actions (change subject, edit note, delete). Delete is undoable from the snackbar.
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val days by viewModel.days.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val pendingUndo by viewModel.pendingUndo.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selected by remember { mutableStateOf<LoggedSession?>(null) }
    var editingNote by remember { mutableStateOf<LoggedSession?>(null) }
    val snackbar = remember { SnackbarHostState() }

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
        Column(modifier = Modifier.fillMaxSize()) {
            val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Spacer(Modifier.height(statusBarHeight + 8.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.history_back),
                        tint = ZenithPlatinum
                    )
                }
                Text(
                    text = stringResource(R.string.history_title),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Light,
                    color = ZenithPlatinum
                )
            }

            if (days.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.history_empty),
                        color = ZenithMuted,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    days.forEach { day ->
                        item(key = "day-${day.date}") { DayHeader(day) }
                        items(day.sessions, key = { it.key }) { session ->
                            SessionRow(session) { selected = session }
                        }
                    }
                    item { Spacer(Modifier.height(96.dp)) }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp)
        )
    }

    selected?.let { session ->
        SessionActionsSheet(
            session = session,
            categoryNames = categories.map { it.name },
            onDismiss = { selected = null },
            onCategory = { name ->
                selected = null
                viewModel.editCategory(session, name, onEditResult)
            },
            onEditNote = {
                selected = null
                editingNote = session
            },
            onDelete = {
                selected = null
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
private fun DayHeader(day: HistoryDay) {
    val date = runCatching { LocalDate.parse(day.date) }.getOrNull()
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = date?.format(DAY_FORMAT) ?: day.date,
            fontSize = 12.sp,
            color = ZenithMuted,
            letterSpacing = 0.8.sp
        )
        Text(text = formatDuration(day.totalSeconds), fontSize = 12.sp, color = ZenithMuted)
    }
}

@Composable
private fun SessionRow(session: LoggedSession, onClick: () -> Unit) {
    val zone = remember(session.key) {
        runCatching { ZoneId.of(session.first.zoneId) }.getOrDefault(ZoneId.systemDefault())
    }
    val start = Instant.ofEpochMilli(session.startTime).atZone(zone).format(TIME_FORMAT)
    val end = Instant.ofEpochMilli(session.endTime).atZone(zone).format(TIME_FORMAT)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(ZenithSurfaceVar)
            .border(1.dp, ZenithBorderSubtle, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(session.category, fontSize = 16.sp, color = ZenithPlatinum, fontWeight = FontWeight.Medium)
            Text(formatDuration(session.totalSeconds), fontSize = 16.sp, color = ZenithPlatinum)
        }
        Text("$start – $end", fontSize = 12.sp, color = ZenithSilver, modifier = Modifier.padding(top = 2.dp))
        if (session.note.isNotBlank()) {
            Text(
                text = session.note,
                fontSize = 13.sp,
                color = ZenithSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
        if (session.interrupted) {
            Text(
                text = stringResource(R.string.history_interrupted),
                fontSize = 11.sp,
                color = ZenithAmber,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SessionActionsSheet(
    session: LoggedSession,
    categoryNames: List<String>,
    onDismiss: () -> Unit,
    onCategory: (String) -> Unit,
    onEditNote: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ZenithSurface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.history_actions_title, session.category, formatDuration(session.totalSeconds)),
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
                color = ZenithPlatinum
            )

            Text(stringResource(R.string.history_change_category), fontSize = 11.sp, color = ZenithMuted, letterSpacing = 0.8.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                categoryNames.forEach { name ->
                    val isCurrent = name == session.category
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(if (isCurrent) ZenithPlatinum else ZenithSurfaceVar)
                            .border(1.dp, ZenithBorderMid, RoundedCornerShape(50.dp))
                            .clickable(enabled = !isCurrent) { onCategory(name) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(name, fontSize = 13.sp, color = if (isCurrent) ZenithBlack else ZenithPlatinum)
                    }
                }
            }

            ActionRow(
                label = stringResource(if (session.note.isBlank()) R.string.history_add_note else R.string.history_edit_note),
                color = ZenithPlatinum,
                onClick = onEditNote
            )
            ActionRow(label = stringResource(R.string.history_delete), color = ZenithRose, onClick = onDelete)
        }
    }
}

@Composable
private fun ActionRow(label: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50.dp))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp)
    ) {
        Text(label, fontSize = 14.sp, color = color, fontWeight = FontWeight.Medium)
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

private val DAY_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
