package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.StudyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// ProfileViewModel
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    val totalSeconds: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> repository.calculateStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val longestStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> calculateLongestStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // All-time category totals sorted by most studied
    val topCategories: StateFlow<List<CategoryTotal>> = repository.getAllSessions()
        .map { sessions -> aggregateCategoryTotals(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSessions: StateFlow<Int> = repository.getAllSessions()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Helpers ───────────────────────────────────────────────────────────

    private fun aggregateCategoryTotals(
        sessions: List<StudySession>
    ): List<CategoryTotal> {
        return sessions
            .groupBy { it.category }
            .map { (category, list) ->
                CategoryTotal(
                    category = category,
                    total    = list.sumOf { it.durationSeconds }
                )
            }
            .sortedByDescending { it.total }
    }

    private fun calculateLongestStreak(dates: List<String>): Int {
        if (dates.isEmpty()) return 0
        val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val sorted = dates
            .map { java.time.LocalDate.parse(it, formatter) }
            .sorted()

        var longest = 1
        var current = 1

        for (i in 1 until sorted.size) {
            current = if (sorted[i] == sorted[i - 1].plusDays(1)) current + 1 else 1
            if (current > longest) longest = current
        }
        return longest
    }
}