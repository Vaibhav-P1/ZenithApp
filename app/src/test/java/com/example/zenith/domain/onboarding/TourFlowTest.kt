package com.example.zenith.domain.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TourFlowTest {

    @Test
    fun stepsRunHomeFirstThenProfile() {
        assertEquals(
            listOf(
                TourTarget.START, TourTarget.SUBJECTS, TourTarget.FIRST_SUBJECT,
                TourTarget.NAV_ANALYTICS, TourTarget.NAV_LEADERBOARD,
                TourTarget.HISTORY, TourTarget.SHARE_CARD
            ),
            TourFlow.steps.map { it.target }
        )
        val firstProfile = TourFlow.steps.indexOfFirst { it.screen == TourScreen.PROFILE }
        assertTrue(TourFlow.steps.drop(firstProfile).all { it.screen == TourScreen.PROFILE })
        assertTrue(TourFlow.steps.take(firstProfile).all { it.screen == TourScreen.HOME })
    }

    @Test
    fun nextWalksTheStepsAndEndsWithNull() {
        var index: Int? = 0
        var seen = 0
        while (index != null) {
            seen++
            index = TourFlow.next(index)
        }
        assertEquals(TourFlow.steps.size, seen)
        assertNull(TourFlow.next(TourFlow.steps.lastIndex))
    }

    @Test
    fun autoStartsOnlyWhenEverythingElseIsOutOfTheWay() {
        assertTrue(ready())
        assertFalse(ready(pending = false))
        assertFalse(ready(pending = null))            // flag not loaded yet
        assertFalse(ready(signedIn = false))
        assertFalse(ready(goalChosen = false))        // the goal sheet comes first
        assertFalse(ready(goalChosen = null))
        assertFalse(ready(restoreSettled = false))    // a restore may still bring a goal or achievements
        assertFalse(ready(unlockOpen = true))
        assertFalse(ready(focusOpen = true))
        assertFalse(ready(onHome = false))
    }

    private fun ready(
        pending: Boolean? = true,
        signedIn: Boolean = true,
        goalChosen: Boolean? = true,
        restoreSettled: Boolean = true,
        unlockOpen: Boolean = false,
        focusOpen: Boolean = false,
        onHome: Boolean = true
    ) = TourFlow.shouldAutoStart(pending, signedIn, goalChosen, restoreSettled, unlockOpen, focusOpen, onHome)
}
