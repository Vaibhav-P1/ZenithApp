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
// AnalyticsViewModel — prepares all data for the Analytics screen
//
// What you'll learn:
//   • combine — merges multiple Flows into one
//   • map — transforms Flow emissions
//   • Data classes as UI state containers (AnalyticsUiState pattern)
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    private val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    // ── Daily ─────────────────────────────────────────────────────────────

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayCategoryBreakdown: StateFlow<List<CategoryTotal>> =
        repository.getTodayCategoryBreakdown()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ── Weekly ────────────────────────────────────────────────────────────
    // Build a list of (dayLabel, seconds) for Mon–Sun of current week

    val weeklyData: StateFlow<List<DayData>> = repository.getAllSessions()
        .map { sessions -> buildWeeklyData(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Monthly ───────────────────────────────────────────────────────────
    // Map of date string → seconds studied, for the current month

    val monthlyHeatmap: StateFlow<Map<String, Int>> = repository.getAllSessions()
        .map { sessions -> buildMonthlyHeatmap(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val totalAllTime: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Builders ──────────────────────────────────────────────────────────

    private fun buildWeeklyData(sessions: List<StudySession>): List<DayData> {
        val today  = LocalDate.now()
        // Get Monday of current week
        val monday = today.minusDays(today.dayOfWeek.value.toLong() - 1)

        return (0..6).map { offset ->
            val date      = monday.plusDays(offset.toLong())
            val dateStr   = date.format(dateFormatter)
            val dayLabel  = date.dayOfWeek.name.take(3)  // "MON", "TUE" etc
            val seconds   = sessions
                .filter { it.date == dateStr }
                .sumOf { it.durationSeconds }

            DayData(
                label   = dayLabel,
                seconds = seconds,
                isToday = date == today
            )
        }
    }

    private fun buildMonthlyHeatmap(sessions: List<StudySession>): Map<String, Int> {
        val currentMonth = LocalDate.now().format(monthFormatter)
        return sessions
            .filter { it.date.startsWith(currentMonth) }
            .groupBy { it.date }
            .mapValues { (_, daySessions) -> daySessions.sumOf { it.durationSeconds } }
    }
}

// ── UI data models ────────────────────────────────────────────────────────────

data class DayData(
    val label: String,      // "MON", "TUE" etc
    val seconds: Int,       // total seconds studied this day
    val isToday: Boolean    // highlight today differently
)