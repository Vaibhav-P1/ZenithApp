package com.example.zenith.domain.usecase

import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.domain.model.Achievements
import javax.inject.Inject

// ─────────────────────────────────────────────────────────────────────────────
// CheckAchievementsUseCase — pure business logic, no Android dependencies
//
// Takes raw stats and returns the full achievement list with
// isUnlocked and progress filled in.
//
// This is what a UseCase is for — logic that doesn't belong in
// ViewModel (too complex) or Repository (not data access).
//
// What you'll learn:
//   • UseCase pattern — single responsibility, pure Kotlin
//   • @Inject constructor — Hilt can inject this anywhere
//   • map on lists — transforming each item
// ─────────────────────────────────────────────────────────────────────────────

class CheckAchievementsUseCase @Inject constructor() {

    fun execute(
        totalSeconds: Int,
        currentStreak: Int,
        categoryTotals: List<CategoryTotal>,    // seconds per subject
        goalStreak: Int = 0                     // consecutive days at or above the daily goal
    ): List<Achievement> {

        val totalHours = totalSeconds / 3600f
        val maxCategoryHours = categoryTotals.maxOfOrNull { it.total / 3600f } ?: 0f

        return Achievements.allAchievements.map { achievement ->
            when (achievement.id) {

                // ── Hours achievements ────────────────────────────────────
                "hours_1"    -> achievement.copy(
                    isUnlocked = totalHours >= 1f,
                    progress   = (totalHours / 1f).coerceIn(0f, 1f)
                )
                "hours_10"   -> achievement.copy(
                    isUnlocked = totalHours >= 10f,
                    progress   = (totalHours / 10f).coerceIn(0f, 1f)
                )
                "hours_50"   -> achievement.copy(
                    isUnlocked = totalHours >= 50f,
                    progress   = (totalHours / 50f).coerceIn(0f, 1f)
                )
                "hours_100"  -> achievement.copy(
                    isUnlocked = totalHours >= 100f,
                    progress   = (totalHours / 100f).coerceIn(0f, 1f)
                )
                "hours_500"  -> achievement.copy(
                    isUnlocked = totalHours >= 500f,
                    progress   = (totalHours / 500f).coerceIn(0f, 1f)
                )
                "hours_1000" -> achievement.copy(
                    isUnlocked = totalHours >= 1000f,
                    progress   = (totalHours / 1000f).coerceIn(0f, 1f)
                )

                // ── Streak achievements ───────────────────────────────────
                "streak_3"   -> achievement.copy(
                    isUnlocked = currentStreak >= 3,
                    progress   = (currentStreak / 3f).coerceIn(0f, 1f)
                )
                "streak_7"   -> achievement.copy(
                    isUnlocked = currentStreak >= 7,
                    progress   = (currentStreak / 7f).coerceIn(0f, 1f)
                )
                "streak_30"  -> achievement.copy(
                    isUnlocked = currentStreak >= 30,
                    progress   = (currentStreak / 30f).coerceIn(0f, 1f)
                )
                "streak_100" -> achievement.copy(
                    isUnlocked = currentStreak >= 100,
                    progress   = (currentStreak / 100f).coerceIn(0f, 1f)
                )

                // ── Subject achievements ──────────────────────────────────
                "subject_10h"  -> achievement.copy(
                    isUnlocked = maxCategoryHours >= 10f,
                    progress   = (maxCategoryHours / 10f).coerceIn(0f, 1f)
                )
                "subject_50h"  -> achievement.copy(
                    isUnlocked = maxCategoryHours >= 50f,
                    progress   = (maxCategoryHours / 50f).coerceIn(0f, 1f)
                )
                "subject_100h" -> achievement.copy(
                    isUnlocked = maxCategoryHours >= 100f,
                    progress   = (maxCategoryHours / 100f).coerceIn(0f, 1f)
                )

                // ── Daily goal achievements ───────────────────────────────
                "goal_streak_3" -> achievement.copy(
                    isUnlocked = goalStreak >= 3,
                    progress   = (goalStreak / 3f).coerceIn(0f, 1f)
                )
                "goal_streak_7" -> achievement.copy(
                    isUnlocked = goalStreak >= 7,
                    progress   = (goalStreak / 7f).coerceIn(0f, 1f)
                )

                else -> achievement
            }
        }
    }
}