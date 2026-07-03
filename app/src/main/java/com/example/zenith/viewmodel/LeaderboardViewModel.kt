package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.repository.LeaderboardRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardViewModel
//
// What you'll learn:
//   • flatMapLatest — switches to a new Flow whenever the source emits
//     Perfect here: when period changes, cancel old leaderboard flow
//     and start a new one for the selected period.
//   • MutableStateFlow as event bus — period selection drives everything
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val leaderboardRepository: LeaderboardRepository,
    private val studyRepository: StudyRepository
) : ViewModel() {

    // Currently selected tab
    private val _selectedPeriod = MutableStateFlow(LeaderboardPeriod.DAILY)
    val selectedPeriod: StateFlow<LeaderboardPeriod> = _selectedPeriod.asStateFlow()

    // Your real seconds for each period — passed to repository
    private val todaySeconds  = studyRepository.getTodaySeconds()
    private val weekSeconds   = studyRepository.getWeekSeconds()
    private val allTimeSeconds = studyRepository.getTotalSecondsAllTime()

    // ── Leaderboard entries ───────────────────────────────────────────────
    // flatMapLatest: when _selectedPeriod changes, the old Flow is cancelled
    // and a new one starts with the new period. Clean and reactive.
    @OptIn(ExperimentalCoroutinesApi::class)
    val leaderboardEntries: StateFlow<List<LeaderboardEntry>> = _selectedPeriod
        .flatMapLatest { period ->
            // Get your seconds for the selected period
            val mySecondsFlow = when (period) {
                LeaderboardPeriod.DAILY    -> todaySeconds
                LeaderboardPeriod.WEEKLY   -> weekSeconds
                LeaderboardPeriod.MONTHLY  -> allTimeSeconds  // approximate
                LeaderboardPeriod.ALL_TIME -> allTimeSeconds
            }

            // Combine your seconds with the leaderboard for this period
            mySecondsFlow.flatMapLatest { mySeconds ->
                leaderboardRepository.getLeaderboard(
                    period    = period,
                    mySeconds = mySeconds
                )
            }
        }
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun onPeriodSelect(period: LeaderboardPeriod) {
        _selectedPeriod.value = period
    }
}