package com.example.zenith.domain.goals

import com.example.zenith.domain.time.StreakCalculator
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyGoalTest {

    private val today = LocalDate.of(2026, 10, 17)

    @Test
    fun halfwayThereIsHalfAFractionAndNotMet() {
        val p = GoalProgress(goalSeconds = 3600, studiedSeconds = 1800)
        assertEquals(0.5f, p.fraction, 0.0001f)
        assertFalse(p.isMet)
        assertEquals(1800, p.remainingSeconds)
    }

    @Test
    fun exactlyOnTheGoalIsMet() {
        val p = GoalProgress(3600, 3600)
        assertTrue(p.isMet)
        assertEquals(1f, p.fraction, 0.0001f)
        assertEquals(0, p.remainingSeconds)
    }

    @Test
    fun overTheGoalIsCappedAtFullAndHasNothingRemaining() {
        val p = GoalProgress(3600, 9000)
        assertTrue(p.isMet)
        assertEquals(1f, p.fraction, 0.0001f)
        assertEquals(0, p.remainingSeconds)
    }

    @Test
    fun aZeroGoalNeverDividesByZeroAndIsNeverMet() {
        val p = GoalProgress(0, 500)
        assertEquals(0f, p.fraction, 0.0001f)
        assertFalse(p.isMet)
    }

    @Test
    fun nothingStudiedIsZero() {
        val p = GoalProgress(3600, 0)
        assertEquals(0f, p.fraction, 0.0001f)
        assertFalse(p.isMet)
    }

    @Test
    fun goalMinutesAreClampedToTheAllowedRange() {
        assertEquals(DailyGoalLimits.MIN_MINUTES, DailyGoalLimits.clamp(0))
        assertEquals(DailyGoalLimits.MIN_MINUTES, DailyGoalLimits.clamp(-30))
        assertEquals(90, DailyGoalLimits.clamp(90))
        assertEquals(DailyGoalLimits.MAX_MINUTES, DailyGoalLimits.clamp(100_000))
    }

    @Test
    fun theDefaultGoalIsSixtyMinutes() {
        assertEquals(60, DailyGoalLimits.DEFAULT_MINUTES)
    }

    // ── Days on which the goal was met, and the streak built from them ──────

    @Test
    fun onlyDaysAtOrAboveTheGoalCount() {
        val totals = mapOf(
            LocalDate.of(2026, 10, 15) to 3600,
            LocalDate.of(2026, 10, 16) to 3599,
            LocalDate.of(2026, 10, 17) to 7200
        )
        assertEquals(
            setOf(LocalDate.of(2026, 10, 15), LocalDate.of(2026, 10, 17)),
            GoalProgress.daysMet(totals, goalSeconds = 3600)
        )
    }

    @Test
    fun noDaysCountWhenTheGoalIsZero() {
        assertTrue(GoalProgress.daysMet(mapOf(today to 100), goalSeconds = 0).isEmpty())
    }

    @Test
    fun goalStreakCountsConsecutiveMetDaysEndingTodayOrYesterday() {
        val totals = mapOf(
            today.minusDays(3) to 4000,
            today.minusDays(2) to 4000,
            today.minusDays(1) to 4000
        )
        val met = GoalProgress.daysMet(totals, 3600)
        assertEquals(3, StreakCalculator.current(met, today))   // today not met yet: run ends yesterday
    }

    @Test
    fun aMissedDayBreaksTheGoalStreak() {
        val totals = mapOf(
            today.minusDays(3) to 4000,
            today.minusDays(2) to 100,     // below goal
            today.minusDays(1) to 4000,
            today to 4000
        )
        assertEquals(2, StreakCalculator.current(GoalProgress.daysMet(totals, 3600), today))
    }
}
