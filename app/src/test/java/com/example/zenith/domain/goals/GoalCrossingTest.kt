package com.example.zenith.domain.goals

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// The goal ring celebrates only when studying carries today's total across the goal.
class GoalCrossingTest {

    @Test
    fun crossingFromBelowToGoalIsJustMet() {
        assertTrue(GoalCrossing.justMet(GoalProgress(3600, 3500), GoalProgress(3600, 3600)))
    }

    @Test
    fun alreadyMetIsNotJustMet() {
        assertFalse(GoalCrossing.justMet(GoalProgress(3600, 3700), GoalProgress(3600, 3800)))
    }

    @Test
    fun firstEmissionIsNeverJustMet() {
        assertFalse(GoalCrossing.justMet(null, GoalProgress(3600, 4000)))
    }

    @Test
    fun goalChangeDownwardIsNotACelebration() {
        assertFalse(GoalCrossing.justMet(GoalProgress(7200, 4000), GoalProgress(3600, 4000)))
    }

    @Test
    fun stillBelowIsNotJustMet() {
        assertFalse(GoalCrossing.justMet(GoalProgress(3600, 1000), GoalProgress(3600, 2000)))
    }
}
