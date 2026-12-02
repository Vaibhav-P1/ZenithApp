package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.repository.EditResult
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.history.HistoryDay
import com.example.zenith.domain.history.HistoryGrouping
import com.example.zenith.domain.history.LoggedSession
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.domain.time.CurrentDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

// History: the signed-in account's sessions grouped by day, with delete (undoable), category
// edit and note edit. A delete is applied to Room at once; the leaderboard sync is only requested
// once the undo window is over, so a delete that is undone never lowers the cloud total.
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val syncScheduler: SyncScheduler,
    currentDate: CurrentDate
) : ViewModel() {

    val days: StateFlow<List<HistoryDay>> = repository.getAllSessions()
        .map(HistoryGrouping::group)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Today's date, so day headers can say "Today" and "Yesterday"; follows midnight. */
    val today: StateFlow<LocalDate> = currentDate.today
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), currentDate.now())

    val categories: StateFlow<List<Category>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _pendingUndo = MutableStateFlow<LoggedSession?>(null)
    /** The session just deleted, while "Undo" is still on offer. */
    val pendingUndo: StateFlow<LoggedSession?> = _pendingUndo.asStateFlow()

    fun delete(session: LoggedSession) {
        viewModelScope.launch {
            if (!repository.deleteSession(session.first)) return@launch
            // A newer delete makes the previous one final.
            if (_pendingUndo.value != null) syncScheduler.requestSync()
            _pendingUndo.value = session
        }
    }

    fun undo() {
        val session = _pendingUndo.value ?: return
        _pendingUndo.value = null
        viewModelScope.launch {
            if (repository.restoreSession(session.first)) syncScheduler.requestSync()
        }
    }

    /** The undo window ended (snackbar dismissed): the delete is final, so ask for a sync. */
    fun commitDelete() {
        if (_pendingUndo.value == null) return
        _pendingUndo.value = null
        syncScheduler.requestSync()
    }

    fun editCategory(session: LoggedSession, category: String, onResult: (EditResult) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.updateCategory(session.first, category)
            if (result == EditResult.Success) syncScheduler.requestSync()
            onResult(result)
        }
    }

    fun editNote(session: LoggedSession, note: String, onResult: (EditResult) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.updateNote(session.first, note)
            if (result == EditResult.Success) syncScheduler.requestSync()   // the note is part of the cloud backup
            onResult(result)
        }
    }
}
