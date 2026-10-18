package com.example.zenith.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.zenith.data.repository.AchievementsProvider
import com.example.zenith.domain.model.Achievement
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AchievementsViewModel @Inject constructor(
    provider: AchievementsProvider
) : ViewModel() {

    val achievements: StateFlow<List<Achievement>> = provider.achievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}
