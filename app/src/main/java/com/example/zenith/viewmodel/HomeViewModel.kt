package com.example.zenith.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.remote.FirestoreRepository
import com.example.zenith.data.repository.AddCategoryResult
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.service.StudyTimerService
import com.example.zenith.ui.components.TimerState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// HomeViewModel — owns UI state for the Home screen
// Delegates background timer state to StudyTimerService (Single Source of Truth)
// ─────────────────────────────────────────────────────────────────────────────

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: StudyRepository,
    private val firestoreRepository: FirestoreRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    // ── Timer state — directly observes StudyTimerService single source of truth ──
    val timerState: StateFlow<TimerState> = StudyTimerService.timerState
    val totalSeconds: StateFlow<Int> = StudyTimerService.totalSeconds
    val selectedCategory: StateFlow<String> = StudyTimerService.selectedCategory

    // ── Stats from database ───────────────────────────────────────────────
    val todaySeconds: StateFlow<Int> = repository.getTodaySeconds()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    val weekSeconds: StateFlow<Int> = repository.getWeekSeconds()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // Streak — derived from all study dates
    val currentStreak: StateFlow<Int> = repository.getAllStudyDates()
        .map { dates -> repository.calculateStreak(dates) }
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    // ── Timer controls — send Intents to StudyTimerService ─────────────────

    fun onStart() {
        context.startForegroundService(
            StudyTimerService.startIntent(context, selectedCategory.value)
        )
    }

    fun onPause() {
        context.startService(StudyTimerService.pauseIntent(context))
    }

    fun onResume() {
        context.startService(StudyTimerService.resumeIntent(context))
    }

    fun onStop() {
        context.startService(StudyTimerService.stopIntent(context))
    }

    fun onCategorySelect(category: String) {
        StudyTimerService.setCategory(category)
    }

    // ── Categories ────────────────────────────────────────────────────────
    val categories: StateFlow<List<Category>> = repository.getAllCategories()
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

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

            if (selectedCategory.value == category.name) {
                val remaining = categories.value.filter { it.name != category.name }
                StudyTimerService.setCategory(remaining.firstOrNull()?.name ?: "")
            }
        }
    }
}