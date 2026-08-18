package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.StudyRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// ProfileViewModel — prepares all-time, daily, weekly, and monthly data for profile & share card
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    val totalSeconds: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthSeconds: StateFlow<Int> = repository.getMonthSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> repository.calculateStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val longestStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> calculateLongestStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // All-time category totals
    val topCategories: StateFlow<List<CategoryTotal>> = repository.getAllSessions()
        .map { sessions -> aggregateCategoryTotals(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Today's category breakdown
    val todayCategoryBreakdown: StateFlow<List<CategoryTotal>> = repository.getTodayCategoryBreakdown()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Weekly category breakdown
    val weekCategoryBreakdown: StateFlow<List<CategoryTotal>> = repository.getAllSessions()
        .map { sessions -> filterAndAggregateForWeek(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Monthly category breakdown
    val monthCategoryBreakdown: StateFlow<List<CategoryTotal>> = repository.getAllSessions()
        .map { sessions -> filterAndAggregateForMonth(sessions) }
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

    private fun filterAndAggregateForWeek(sessions: List<StudySession>): List<CategoryTotal> {
        val today = LocalDate.now()
        val monday = today.minusDays(today.dayOfWeek.value.toLong() - 1)
        val mondayStr = monday.format(dateFormatter)
        val todayStr = today.format(dateFormatter)

        return sessions
            .filter { it.date in mondayStr..todayStr }
            .groupBy { it.category }
            .map { (category, list) -> CategoryTotal(category, list.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.total }
    }

    private fun filterAndAggregateForMonth(sessions: List<StudySession>): List<CategoryTotal> {
        val currentMonthStr = LocalDate.now().format(monthFormatter)
        return sessions
            .filter { it.date.startsWith(currentMonthStr) }
            .groupBy { it.category }
            .map { (category, list) -> CategoryTotal(category, list.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.total }
    }

    private fun calculateLongestStreak(dates: List<String>): Int {
        if (dates.isEmpty()) return 0
        val sorted = dates
            .map { LocalDate.parse(it, dateFormatter) }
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