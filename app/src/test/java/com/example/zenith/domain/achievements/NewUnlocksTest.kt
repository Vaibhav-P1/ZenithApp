package com.example.zenith.domain.achievements

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Which achievements get the "unlocked" moment. The first time an account is seen (including
// right after this update) everything already unlocked is recorded silently, so nobody gets a
// flood of old celebrations.
class NewUnlocksTest {

    @Test
    fun firstRunForAccountSeedsWithoutShowing() {
        assertEquals(
            UnlockCheck(emptyList(), setOf("hours_1", "streak_3")),
            NewUnlocks.check(setOf("hours_1", "streak_3"), null)
        )
    }

    @Test
    fun newUnlockIsShown() {
        assertEquals(listOf("streak_7"), NewUnlocks.check(setOf("hours_1", "streak_7"), setOf("hours_1")).toShow)
    }

    @Test
    fun seenUnlockIsNotShownAgain() {
        assertTrue(NewUnlocks.check(setOf("hours_1"), setOf("hours_1")).toShow.isEmpty())
    }

    @Test
    fun severalNewUnlocksKeepCatalogueOrder() {
        assertEquals(listOf("hours_10", "streak_7"), NewUnlocks.check(setOf("streak_7", "hours_10"), emptySet()).toShow)
    }

    @Test
    fun seenSetIsUnchangedUntilAcknowledged() {
        assertEquals(setOf("hours_1"), NewUnlocks.check(setOf("hours_1", "streak_7"), setOf("hours_1")).seenAfter)
    }

    @Test
    fun seenKeysDifferPerAccount() {
        assertNotEquals(NewUnlocks.seenKey("a"), NewUnlocks.seenKey("b"))
    }
}
