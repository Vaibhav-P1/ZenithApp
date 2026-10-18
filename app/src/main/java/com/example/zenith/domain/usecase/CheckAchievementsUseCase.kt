package com.example.zenith.domain.usecase

import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.domain.model.Achievements
import javax.inject.Inject

// Pure business logic: raw stats in, the full achievement list with isUnlocked, progress and
// current filled in out.
class CheckAchievementsUseCase @Inject constructor() {

    fun execute(
        totalSeconds: Int,
        currentStreak: Int,
        categoryTotals: List<CategoryTotal>,    // all-time seconds per subject
        goalStreak: Int = 0                     // consecutive days at or above the daily goal
    ): List<Achievement> {

        val totalHours = totalSeconds / 3600f
        val maxCategoryHours = categoryTotals.maxOfOrNull { it.total / 3600f } ?: 0f

        return Achievements.allAchievements.map { achievement ->
            val current = when (achievement.category) {
                AchievementCategory.HOURS   -> totalHours
                AchievementCategory.STREAK  -> currentStreak.toFloat()
                AchievementCategory.SUBJECT -> maxCategoryHours
                AchievementCategory.GOAL    -> goalStreak.toFloat()
            }
            achievement.copy(
                isUnlocked = current >= achievement.target,
                progress   = (current / achievement.target).coerceIn(0f, 1f),
                current    = current
            )
        }
    }
}
