package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.GoalRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.stats.DayReport
import com.example.zenith.domain.stats.DayReports
import com.example.zenith.domain.stats.MonthWindow
import com.example.zenith.domain.stats.PeriodTotals
import com.example.zenith.domain.stats.StripDay
import com.example.zenith.domain.stats.SubjectTotal
import com.example.zenith.domain.time.TimeSource
import com.example.zenith.domain.time.PeriodKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// AnalyticsViewModel — prepares rich, comprehensive data for Analytics screen
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val repository: StudyRepository,
    goalRepository: GoalRepository,
    private val time: TimeSource
) : ViewModel() {

    private val dateFormatter  = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    // The current local date; follows midnight so the week/month views roll over by themselves.
    val today: StateFlow<LocalDate> = repository.today
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LocalDate.now())

    // ── Daily ─────────────────────────────────────────────────────────────

    /** The daily goal in seconds: the goal line on the week chart and the Day tab's goal card. */
    val dailyGoalSeconds: StateFlow<Int> = goalRepository.goalMinutes()
        .map { it * 60 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // null = today (so the tab follows midnight by itself)
    private val selectedDate = MutableStateFlow<LocalDate?>(null)

    /** The day shown on the Day tab, or null when it is today. */
    val chosenDate: StateFlow<LocalDate?> = selectedDate.asStateFlow()

    fun selectDate(date: LocalDate?) {
        selectedDate.value = date
    }

    /** The chosen day's totals, sessions, subjects and goal state. */
    val dayReport: StateFlow<DayReport?> =
        combine(repository.getAllSessions(), repository.today, selectedDate, dailyGoalSeconds) { sessions, today, chosen, goal ->
            DayReports.build(sessions, chosen ?: today, goal)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** The seven-day strip above the Day tab. */
    val dayStrip: StateFlow<List<StripDay>> =
        combine(repository.getAllSessions(), repository.today, dailyGoalSeconds) { sessions, today, goal ->
            DayReports.strip(sessions, today, goal)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Wall-clock time, refreshed each minute, for the "now" marker on today's timeline. */
    val nowMillis: StateFlow<Long> = flow {
        while (true) {
            emit(time.wallMs())
            delay(60_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), time.wallMs())

    val zoneId: ZoneId get() = time.zoneId()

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

    /** Total of the Monday-to-Sunday week before this one, for the "vs last week" chip. */
    val lastWeekSeconds: StateFlow<Int> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            val (from, to) = PeriodTotals.previousWeek(PeriodKeys.weekStart(today))
            PeriodTotals.secondsBetween(sessions, from, to)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val weekSubjectBreakdown: StateFlow<List<SubjectTotal>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            val monday = PeriodKeys.weekStart(today)
            PeriodTotals.bySubject(sessions, monday, monday.plusDays(6))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ── Monthly ───────────────────────────────────────────────────────────

    // null = the current month (so the tab follows the month rollover by itself)
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    /** The month shown on the Month tab and whether the arrows can move. */
    val monthWindow: StateFlow<MonthWindow> =
        combine(repository.getAllSessions(), repository.today, selectedMonth) { sessions, today, chosen ->
            MonthWindow.of(chosen ?: YearMonth.from(today), today, MonthWindow.earliestOf(sessions.map { it.date }))
        }.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000),
            MonthWindow.of(YearMonth.now(), LocalDate.now(), null)
        )

    fun previousMonth() = moveMonth(-1)

    fun nextMonth() = moveMonth(1)

    private fun moveMonth(by: Long) {
        val window = monthWindow.value
        if ((by < 0 && !window.canGoBack) || (by > 0 && !window.canGoForward)) return
        val target = window.month.plusMonths(by)
        // Landing on the current month goes back to "follow today".
        selectedMonth.value = if (target == YearMonth.from(today.value)) null else target
    }

    private val sessionsAndWindow = combine(repository.getAllSessions(), monthWindow) { s, w -> s to w }

    val monthlyHeatmap: StateFlow<Map<String, Int>> =
        sessionsAndWindow.map { (sessions, window) ->
            buildMonthlyHeatmap(sessions, window.month)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val monthlyActiveDaysCount: StateFlow<Int> = monthlyHeatmap.map { heatmap ->
        heatmap.values.count { it > 0 }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthlyTotalSeconds: StateFlow<Int> = monthlyHeatmap.map { heatmap ->
        heatmap.values.sum()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Total of the whole calendar month before the shown one, for the "vs last month" chip. */
    val lastMonthSeconds: StateFlow<Int> =
        sessionsAndWindow.map { (sessions, window) ->
            val (from, to) = PeriodTotals.previousMonth(window.start)
            PeriodTotals.secondsBetween(sessions, from, to)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthSubjectBreakdown: StateFlow<List<SubjectTotal>> =
        sessionsAndWindow.map { (sessions, window) ->
            PeriodTotals.bySubject(sessions, window.start, window.end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Days of the shown month (so far, for the current month) that reached the daily goal. */
    val monthGoalMetDays: StateFlow<Int> =
        combine(sessionsAndWindow, dailyGoalSeconds) { (sessions, window), goal ->
            PeriodTotals.goalMetDays(sessions, window.start, window.end, goal)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Days counted in the shown month, today included: the denominator for "15 of 17". */
    val monthDaysSoFar: StateFlow<Int> = monthWindow
        .map { it.daysCounted }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1)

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

    private fun buildMonthlyHeatmap(sessions: List<StudySession>, month: YearMonth): Map<String, Int> {
        val prefix = month.format(monthFormatter)
        return sessions
            .filter { it.date.startsWith(prefix) }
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