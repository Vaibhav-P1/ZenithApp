package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.FirestoreRepository
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardViewModel — now reads real data from Firestore
//
// callbackFlow in FirestoreRepository means the leaderboard
// updates in real-time — no manual refresh needed.
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val firestoreRepository: FirestoreRepository
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(LeaderboardPeriod.DAILY)
    val selectedPeriod: StateFlow<LeaderboardPeriod> = _selectedPeriod.asStateFlow()

    // Loading state
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    // flatMapLatest — when period changes, cancel old Firestore listener
    // and attach a new one for the selected period
    @OptIn(ExperimentalCoroutinesApi::class)
    val leaderboardEntries: StateFlow<List<LeaderboardEntry>> = _selectedPeriod
        .flatMapLatest { period ->
            _isLoading.value = true
            firestoreRepository
                .getLeaderboard(period)
                .onEach { _isLoading.value = false }  // loading done when first emit arrives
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