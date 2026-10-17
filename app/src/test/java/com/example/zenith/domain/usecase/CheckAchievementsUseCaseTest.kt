package com.example.zenith.domain.usecase

import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.domain.model.Achievements
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckAchievementsUseCaseTest {

    private val useCase = CheckAchievementsUseCase()

    private fun run(goalStreak: Int, totalSeconds: Int = 0): List<Achievement> =
        useCase.execute(
            totalSeconds = totalSeconds,
            currentStreak = 0,
            categoryTotals = emptyList(),
            goalStreak = goalStreak
        )

    private fun List<Achievement>.byId(id: String) = first { it.id == id }

    @Test
    fun goalStreakAchievementsExistInTheirOwnCategory() {
        val goal = Achievements.allAchievements.filter { it.category == AchievementCategory.GOAL }
        assertEquals(listOf("goal_streak_3", "goal_streak_7"), goal.map { it.id })
    }

    @Test
    fun threeDaysOnTargetUnlocksTheFirstGoalAchievementOnly() {
        val result = run(goalStreak = 3)
        assertTrue(result.byId("goal_streak_3").isUnlocked)
        assertFalse(result.byId("goal_streak_7").isUnlocked)
        assertEquals(3f / 7f, result.byId("goal_streak_7").progress, 0.0001f)
    }

    @Test
    fun twoDaysOnTargetIsStillLockedWithPartialProgress() {
        val a = run(goalStreak = 2).byId("goal_streak_3")
        assertFalse(a.isUnlocked)
        assertEquals(2f / 3f, a.progress, 0.0001f)
    }

    @Test
    fun sevenDaysOnTargetUnlocksBoth() {
        val result = run(goalStreak = 7)
        assertTrue(result.byId("goal_streak_3").isUnlocked)
        assertTrue(result.byId("goal_streak_7").isUnlocked)
        assertEquals(1f, result.byId("goal_streak_7").progress, 0.0001f)
    }

    @Test
    fun goalStreakDoesNotAffectTheExistingAchievements() {
        val result = run(goalStreak = 7, totalSeconds = 3600)
        assertTrue(result.byId("hours_1").isUnlocked)
        assertFalse(result.byId("hours_10").isUnlocked)
        assertFalse(result.byId("streak_3").isUnlocked)
    }

    @Test
    fun achievementIdsAreUnique() {
        val ids = Achievements.allAchievements.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }
}
