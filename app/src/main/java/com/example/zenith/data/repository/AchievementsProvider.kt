package com.example.zenith.data.repository

import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.usecase.CheckAchievementsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

/** The achievement list for the signed-in account, shared by the Achievements and Profile screens. */
class AchievementsProvider @Inject constructor(
    repository: StudyRepository,
    goalRepository: GoalRepository,
    private val check: CheckAchievementsUseCase
) {
    val achievements: Flow<List<Achievement>> = combine(
        repository.getTotalSecondsAllTime(),
        repository.currentStreak(),
        repository.getAllCategoryTotals(),
        goalRepository.goalStreak()
    ) { totalSeconds, streak, categoryTotals, goalStreak ->
        check.execute(
            totalSeconds   = totalSeconds,
            currentStreak  = streak,
            categoryTotals = categoryTotals,
            goalStreak     = goalStreak
        )
    }
}
