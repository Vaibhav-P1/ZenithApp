package com.example.zenith.domain.goals

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Focus mode adds the running session's part of today to the saved total, so its goal bar moves.
class GoalProgressLiveTest {

    @Test
    fun runningSecondsMoveTheBar() {
        val saved = GoalProgress(goalSeconds = 3600, studiedSeconds = 600)
        val live = saved.plusStudied(1200)

        assertEquals(1800, live.studiedSeconds)
        assertEquals(3600, live.goalSeconds)
        assertEquals(0.5f, live.fraction, 0.0001f)
    }

    @Test
    fun theRunningSessionCanReachTheGoal() {
        val live = GoalProgress(3600, 3000).plusStudied(600)
        assertTrue(live.isMet)
        assertEquals(1f, live.fraction, 0.0001f)
    }

    @Test
    fun nothingRunningLeavesTheSavedTotal() {
        val saved = GoalProgress(3600, 900)
        assertEquals(saved, saved.plusStudied(0))
        assertFalse(saved.plusStudied(0).isMet)
    }

    @Test
    fun negativeSecondsNeverPullTheBarBack() {
        val saved = GoalProgress(3600, 900)
        assertEquals(saved, saved.plusStudied(-50))
    }
}
