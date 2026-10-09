package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.time.PeriodKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// AnalyticsViewModel — prepares rich, comprehensive data for Analytics screen
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: StudyRepository
) : ViewModel() {

    private val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    // The current local date; follows midnight so the week/month views roll over by themselves.
    val today: StateFlow<LocalDate> = repository.today
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now())

    // ── Daily ─────────────────────────────────────────────────────────────

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todayCategoryBreakdown: StateFlow<List<CategoryTotal>> =
        repository.getTodayCategoryBreakdown()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todaySessions: StateFlow<List<StudySession>> = repository.getTodaySessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val todayAvgSessionSeconds: StateFlow<Int> = todaySessions.map { sessions ->
        if (sessions.isEmpty()) 0 else (sessions.sumOf { it.durationSeconds } / sessions.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Weekly ────────────────────────────────────────────────────────────

    val weeklyData: StateFlow<List<DayData>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            buildWeeklyData(sessions, today)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val weeklyDailyAverageSeconds: StateFlow<Int> = weeklyData.map { days ->
        val activeDays = days.count { it.seconds > 0 }
        if (activeDays == 0) 0 else days.sumOf { it.seconds } / activeDays
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Monthly ───────────────────────────────────────────────────────────

    val monthlyHeatmap: StateFlow<Map<String, Int>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            buildMonthlyHeatmap(sessions, today)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val monthlyActiveDaysCount: StateFlow<Int> = monthlyHeatmap.map { heatmap ->
        heatmap.values.count { it > 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthlyTotalSeconds: StateFlow<Int> = monthlyHeatmap.map { heatmap ->
        heatmap.values.sum()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalAllTime: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Day Details Lookup (for Day Selection Inspection) ──────────────────

    val dateDetailMap: StateFlow<Map<String, DayDetail>> = repository.getAllSessions()
        .map { sessions -> buildDateDetailMap(sessions) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // ── Builders ──────────────────────────────────────────────────────────

    private fun buildWeeklyData(sessions: List<StudySession>, today: LocalDate): List<DayData> {
        val monday = PeriodKeys.weekStart(today)

        return (0..6).map { offset ->
            val date      = monday.plusDays(offset.toLong())
            val dateStr   = date.format(dateFormatter)
            val dayLabel  = date.dayOfWeek.name.take(3)  // "MON", "TUE" etc
            val seconds   = sessions
                .filter { it.date == dateStr }
                .sumOf { it.durationSeconds }

            DayData(
                label   = dayLabel,
                dateStr = dateStr,
                seconds = seconds,
                isToday = date == today
            )
        }
    }

    private fun buildMonthlyHeatmap(sessions: List<StudySession>, today: LocalDate): Map<String, Int> {
        val currentMonth = today.format(monthFormatter)
        return sessions
            .filter { it.date.startsWith(currentMonth) }
            .groupBy { it.date }
            .mapValues { (_, daySessions) -> daySessions.sumOf { it.durationSeconds } }
    }

    private fun buildDateDetailMap(sessions: List<StudySession>): Map<String, DayDetail> {
        return sessions.groupBy { it.date }.mapValues { (dateStr, daySessions) ->
            val totalSec = daySessions.sumOf { it.durationSeconds }
            val categoryBreakdown = daySessions.groupBy { it.category }
                .map { (cat, catSessions) ->
                    DayCategoryBreakdown(cat, catSessions.sumOf { it.durationSeconds })
                }
                .sortedByDescending { it.seconds }
            DayDetail(
                dateStr = dateStr,
                totalSeconds = totalSec,
                categories = categoryBreakdown
            )
        }
    }
}

// ── UI data models ────────────────────────────────────────────────────────────

data class DayData(
    val label: String,      // "MON", "TUE" etc
    val dateStr: String,    // "2024-01-15"
    val seconds: Int,       // total seconds studied this day
    val isToday: Boolean    // highlight today differently
)

data class DayCategoryBreakdown(
    val category: String,
    val seconds: Int
)

data class DayDetail(
    val dateStr: String,
    val totalSeconds: Int,
    val categories: List<DayCategoryBreakdown>
)