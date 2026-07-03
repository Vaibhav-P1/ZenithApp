package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.usecase.CheckAchievementsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// AchievementsViewModel
//
// What you'll learn:
//   • combine — merging 3 flows into one
//   • Injecting a UseCase into a ViewModel
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val checkAchievements: CheckAchievementsUseCase
) : ViewModel() {

    // Streak data
    val currentStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> repository.calculateStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val longestStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> calculateLongestStreak(dates) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // Achievements — combine 3 flows into one computation
    val achievements: StateFlow<List<Achievement>> = combine(
        repository.getTotalSecondsAllTime(),
        repository.getAllStudyDates().map { calculateStreak(it) },
        repository.getTodayCategoryBreakdown()
    ) { totalSeconds, streak, categoryTotals ->
        checkAchievements.execute(
            totalSeconds   = totalSeconds,
            currentStreak  = streak,
            categoryTotals = categoryTotals
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSeconds: StateFlow<Int> = repository.getTotalSecondsAllTime()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ── Streak helpers ────────────────────────────────────────────────────

    private fun calculateStreak(dates: List<String>): Int =
        repository.calculateStreak(dates)

    private fun calculateLongestStreak(dates: List<String>): Int {
        if (dates.isEmpty()) return 0

        val formatter = java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val sorted = dates
            .map { java.time.LocalDate.parse(it, formatter) }
            .sorted()

        var longest = 1
        var current = 1

        for (i in 1 until sorted.size) {
            current = if (sorted[i] == sorted[i - 1].plusDays(1)) {
                current + 1
            } else {
                1
            }
            if (current > longest) longest = current
        }

        return longest
    }
}