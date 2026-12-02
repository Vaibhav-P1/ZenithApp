package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.FirestoreLeaderboardGateway
import com.example.zenith.data.remote.LeaderboardResult
import com.example.zenith.domain.model.LeaderboardEntry
import com.example.zenith.domain.model.LeaderboardPeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// LeaderboardViewModel — period selection plus the live board for it.
// A failure is reported as loadError (never as an empty board), and retry() resubscribes.
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class LeaderboardViewModel @Inject constructor(
    private val gateway: FirestoreLeaderboardGateway
) : ViewModel() {

    private val _selectedPeriod = MutableStateFlow(LeaderboardPeriod.DAILY)
    val selectedPeriod: StateFlow<LeaderboardPeriod> = _selectedPeriod.asStateFlow()

    private val retryTick = MutableStateFlow(0)

    // Pull to refresh: the board stays on screen until the fresh answer replaces it.
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    // null while the first answer for the selected period is on its way
    @OptIn(ExperimentalCoroutinesApi::class)
    private val result: StateFlow<LeaderboardResult?> =
        combine(_selectedPeriod, retryTick) { period, _ -> period }
            .flatMapLatest { period -> gateway.observe(period).map<LeaderboardResult, LeaderboardResult?> { it }.onStart { emit(null) } }
            .onEach { if (it != null) _isRefreshing.value = false }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val leaderboardEntries: StateFlow<List<LeaderboardEntry>> = result
        .filter { it != null || !_isRefreshing.value }   // a refresh keeps the old rows meanwhile
        .map { (it as? LeaderboardResult.Data)?.entries ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isLoading: StateFlow<Boolean> = combine(result, _isRefreshing) { r, refreshing -> r == null && !refreshing }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val loadError: StateFlow<Boolean> = result
        .map { it is LeaderboardResult.Error }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun onPeriodSelect(period: LeaderboardPeriod) {
        _selectedPeriod.value = period
    }

    fun retry() {
        retryTick.value++
    }

    /** Pull to refresh: resubscribe without blanking the board. */
    fun refresh() {
        _isRefreshing.value = true
        retryTick.value++
    }
}
