package com.example.zenith.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.remote.FirestoreRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.service.StudyTimerService
import com.example.zenith.ui.components.TimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.repository.AddCategoryResult

// ─────────────────────────────────────────────────────────────────────────────
// HomeViewModel — owns all state for the Home screen
//
// Why move state here from HomeScreen?
//   • Survives configuration changes (screen rotation)
//   • Survives navigation — timer keeps running when you switch tabs
//   • Testable without a UI
//
// @HiltViewModel — lets Hilt inject the repository automatically
//
// StateFlow vs Flow:
//   • Flow        — cold, only runs when collected
//   • StateFlow   — hot, always holds the latest value, UI reads it anytime
//   • MutableStateFlow — the private writable version inside ViewModel
//
// What you'll learn:
//   • ViewModel lifecycle — why it outlives Activity/Composable
//   • StateFlow / MutableStateFlow — the ViewModel → UI data pipeline
//   • viewModelScope — coroutine scope tied to ViewModel lifetime
//   • Job — a handle to a running coroutine you can cancel
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val firestoreRepository: FirestoreRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // ── Timer state ───────────────────────────────────────────────────────

    private val _timerState = MutableStateFlow(TimerState.IDLE)
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _totalSeconds = MutableStateFlow(0)
    val totalSeconds: StateFlow<Int> = _totalSeconds.asStateFlow()

    private val _selectedCategory = MutableStateFlow("DSA")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // Track when session started — needed to save the correct startTime
    private var sessionStartTime: Long = 0L

    // Job handle for the timer tick coroutine — we cancel it on pause/stop
    private var timerJob: Job? = null

    // ── Stats from database ───────────────────────────────────────────────
    // stateIn converts a Flow into a StateFlow that starts immediately
    // and holds the last emitted value for the UI to read anytime.
    //
    // SharingStarted.WhileSubscribed(5000) — keeps the flow alive for 5
    // seconds after the last collector disappears (handles screen rotation)

    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(
            scope         = viewModelScope,
            started       = SharingStarted.WhileSubscribed(5000),
            initialValue  = 0
        )

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(
            scope         = viewModelScope,
            started       = SharingStarted.WhileSubscribed(5000),
            initialValue  = 0
        )

    // Streak — derived from all study dates
    val currentStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> repository.calculateStreak(dates) }
        .stateIn(
            scope         = viewModelScope,
            started       = SharingStarted.WhileSubscribed(5000),
            initialValue  = 0
        )

    // ── Timer controls ────────────────────────────────────────────────────

    fun onStart() {
        sessionStartTime = System.currentTimeMillis()
        _timerState.value = TimerState.RUNNING
        startTicking()

        // Start foreground service
        context.startForegroundService(
            StudyTimerService.startIntent(context, _selectedCategory.value)
        )
    }

    fun onPause() {
        _timerState.value = TimerState.PAUSED
        timerJob?.cancel()  // stop the tick coroutine

        // Pause notification
        context.startService(StudyTimerService.pauseIntent(context))
    }

    fun onResume() {
        _timerState.value = TimerState.RUNNING
        startTicking()      // restart ticking from current seconds

        // Resume notification
        context.startService(StudyTimerService.resumeIntent(context))
    }

    fun onStop() {
        timerJob?.cancel()

        val duration = _totalSeconds.value
        val category = _selectedCategory.value
        val start    = sessionStartTime
        val end      = System.currentTimeMillis()

        // Stop service first
        context.startService(StudyTimerService.stopIntent(context))

        viewModelScope.launch {
            // Save locally
            repository.saveSession(
                category        = category,
                durationSeconds = duration,
                startTime       = start,
                endTime         = end
            )

            // Sync to Firestore
            launch {
                try {
                    val todaySeconds  = repository.getTodaySeconds().first()
                    val weekSeconds   = repository.getWeekSeconds().first()
                    val monthSeconds  = repository.getMonthSeconds().first()
                    val allTime       = repository.getTotalSecondsAllTime().first()

                    firestoreRepository.syncUserToLeaderboard(
                        todaySeconds   = todaySeconds,
                        weekSeconds    = weekSeconds,
                        monthSeconds   = monthSeconds,
                        allTimeSeconds = allTime
                    )

                } catch (e: Exception) {
                    Log.e("Zenith", "Firestore sync failed: ${e.message}", e)
                }
            }
        }

        _timerState.value   = TimerState.IDLE
        _totalSeconds.value = 0
        sessionStartTime    = 0L
    }


    fun onCategorySelect(category: String) {
        // Only allow category change when timer is idle
        if (_timerState.value == TimerState.IDLE) {
            _selectedCategory.value = category
        }
    }

    // ── Categories ────────────────────────────────────────────────────────
    val categories: StateFlow<List<Category>> = repository.getAllCategories()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Seed defaults on first launch
    init {
        viewModelScope.launch {
            repository.seedDefaultCategories()
        }
    }

    suspend fun addCategory(name: String): AddCategoryResult =
        repository.addCategory(name)

    fun deleteCategory(category: Category) {
        viewModelScope.launch {
            repository.deleteCategory(category)

            // If deleted category was selected, switch to first available
            if (_selectedCategory.value == category.name) {
                val remaining = categories.value
                    .filter { it.name != category.name }
                _selectedCategory.value = remaining.firstOrNull()?.name ?: ""
            }
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────

    private fun startTicking() {
        // Cancel any existing tick job before starting a new one
        timerJob?.cancel()

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _totalSeconds.value++
            }
        }
    }

    // Cancel timer job when ViewModel is destroyed
    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}