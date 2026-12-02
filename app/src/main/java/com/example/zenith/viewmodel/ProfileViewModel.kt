package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.AchievementsProvider
import com.example.zenith.data.repository.GoalRepository
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.domain.stats.DayReports
import com.example.zenith.domain.stats.StripDay
import kotlinx.coroutines.launch
import com.example.zenith.domain.time.PeriodKeys
import com.example.zenith.domain.time.StreakCalculator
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
    private val repository: StudyRepository,
    private val goalRepository: GoalRepository,
    private val syncScheduler: SyncScheduler,
    achievementsProvider: AchievementsProvider
) : ViewModel() {

    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val monthFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

    val goalMinutes: StateFlow<Int> = goalRepository.goalMinutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DailyGoalLimits.DEFAULT_MINUTES)

    fun changeGoal(deltaMinutes: Int) {
        viewModelScope.launch {
            goalRepository.setGoalMinutes(goalMinutes.value + deltaMinutes)
            syncScheduler.requestSync()   // the goal is part of the private cloud backup
        }
    }

    val totalSeconds: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val monthSeconds: StateFlow<Int> = repository.getMonthSeconds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val currentStreak: StateFlow<Int> = repository.currentStreak()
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
    val weekCategoryBreakdown: StateFlow<List<CategoryTotal>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            filterAndAggregateForWeek(sessions, today)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Monthly category breakdown
    val monthCategoryBreakdown: StateFlow<List<CategoryTotal>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            filterAndAggregateForMonth(sessions, today)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSessions: StateFlow<Int> = repository.getAllSessions()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Unlocked achievements out of all of them: drives the level shown next to the avatar. */
    val achievementsUnlocked: StateFlow<Int> = achievementsProvider.achievements
        .map { list -> list.count { it.isUnlocked } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val achievementsTotal: StateFlow<Int> = achievementsProvider.achievements
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** The last seven days, oldest first, for the small bar chart on the total-focus card. */
    val lastSevenDays: StateFlow<List<StripDay>> =
        combine(repository.getAllSessions(), repository.today) { sessions, today ->
            DayReports.strip(sessions, today, goalSeconds = 0)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

    private fun filterAndAggregateForWeek(sessions: List<StudySession>, today: LocalDate): List<CategoryTotal> {
        val monday = PeriodKeys.weekStart(today)
        val mondayStr = monday.format(dateFormatter)
        val todayStr = today.format(dateFormatter)

        return sessions
            .filter { it.date in mondayStr..todayStr }
            .groupBy { it.category }
            .map { (category, list) -> CategoryTotal(category, list.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.total }
    }

    private fun filterAndAggregateForMonth(sessions: List<StudySession>, today: LocalDate): List<CategoryTotal> {
        val currentMonthStr = today.format(monthFormatter)
        return sessions
            .filter { it.date.startsWith(currentMonthStr) }
            .groupBy { it.category }
            .map { (category, list) -> CategoryTotal(category, list.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.total }
    }

    private fun calculateLongestStreak(dates: List<String>): Int =
        StreakCalculator.longest(dates.map { LocalDate.parse(it, dateFormatter) })
}