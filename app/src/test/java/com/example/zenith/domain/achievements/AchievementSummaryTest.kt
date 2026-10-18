package com.example.zenith.domain.achievements

import com.example.zenith.domain.model.Achievement
import com.example.zenith.domain.model.AchievementCategory
import com.example.zenith.domain.model.Achievements
import com.example.zenith.domain.usecase.CheckAchievementsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AchievementSummaryTest {

    private fun a(id: String, progress: Float, cat: AchievementCategory = AchievementCategory.HOURS) =
        Achievement(
            id = id, titleRes = 0, descriptionRes = 0, shortRes = 0, category = cat, target = 10,
            isUnlocked = progress >= 1f, progress = progress
        )

    // ── level ────────────────────────────────────────────────────────────

    @Test fun levelStartsAtOneAndNeedsTwoUnlocksForTheNext() {
        assertEquals(AchievementLevel(level = 1, nextAt = 2), AchievementLevel.of(0))
        assertEquals(AchievementLevel(level = 1, nextAt = 2), AchievementLevel.of(1))
    }

    @Test fun sixUnlocksIsLevelThreeWithTwoToGo() {
        val l = AchievementLevel.of(6)
        assertEquals(3, l.level)
        assertEquals(8, l.nextAt)
        assertEquals(2, l.moreToNext(6))
    }

    @Test fun everythingUnlockedIsTheTopLevelWithNothingNext() {
        val l = AchievementLevel.of(15)
        assertEquals(AchievementLevel.COUNT, l.level)
        assertNull(l.nextAt)
        assertEquals(0, l.moreToNext(15))
    }

    @Test fun levelNeverDecreasesAsUnlocksGrow() {
        val levels = (0..15).map { AchievementLevel.of(it).level }
        assertEquals(levels.sorted(), levels)
        assertEquals(1, levels.first())
        assertEquals(AchievementLevel.COUNT, levels.last())
    }

    // ── next up ──────────────────────────────────────────────────────────

    @Test fun nextUpIsTheLockedOneClosestToDone() {
        val list = listOf(a("x", 1f), a("y", 0.3f), a("z", 0.68f), a("w", 0.1f))
        assertEquals("z", AchievementSummary.nextUp(list)?.id)
    }

    @Test fun nextUpIsNullWhenEverythingIsUnlocked() {
        assertNull(AchievementSummary.nextUp(listOf(a("x", 1f), a("y", 1f))))
    }

    @Test fun nextUpKeepsListOrderOnATie() {
        assertEquals("y", AchievementSummary.nextUp(listOf(a("x", 1f), a("y", 0.5f), a("z", 0.5f)))?.id)
    }

    // ── first locked in a category ───────────────────────────────────────

    @Test fun firstLockedInCategoryFallsBackToTheFirstWhenAllUnlocked() {
        val hours = listOf(a("h1", 1f), a("h2", 1f))
        assertEquals("h1", AchievementSummary.firstToShow(hours)?.id)
        assertEquals("h2", AchievementSummary.firstToShow(listOf(a("h1", 1f), a("h2", 0.2f)))?.id)
        assertNull(AchievementSummary.firstToShow(emptyList()))
    }

    // ── remaining ────────────────────────────────────────────────────────

    private fun run(totalSeconds: Int = 0, streak: Int = 0, goal: Int = 0) =
        CheckAchievementsUseCase().execute(totalSeconds, streak, emptyList(), goal)
            .associateBy { it.id }

    @Test fun remainingHoursRoundsUpAndIsExactOnWholeHours() {
        val r = run(totalSeconds = 34 * 3600)
        assertEquals(16, r.getValue("hours_50").remaining())
        assertEquals(66, r.getValue("hours_100").remaining())
        assertEquals(17, run(totalSeconds = 33 * 3600 + 60).getValue("hours_50").remaining())
    }

    @Test fun remainingDaysCountsWholeDays() {
        val r = run(streak = 9, goal = 5)
        assertEquals(21, r.getValue("streak_30").remaining())
        assertEquals(2, r.getValue("goal_streak_7").remaining())
    }

    @Test fun unlockedHasNothingRemaining() {
        assertEquals(0, run(totalSeconds = 34 * 3600).getValue("hours_10").remaining())
    }

    @Test fun everyAchievementHasADistinctIdAndATarget() {
        val all = Achievements.allAchievements
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertTrue(all.all { it.target > 0 })
        assertEquals(15, all.size)
    }
}
