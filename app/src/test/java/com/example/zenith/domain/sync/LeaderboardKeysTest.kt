package com.example.zenith.domain.sync

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// Deleting an account must remove the person's entry from EVERY leaderboard document they could
// have written. Entries live under one document per day, week, month and all-time, and the cloud
// cannot be searched by user, so the possible keys are listed.
class LeaderboardKeysTest {

    private val from = LocalDate.of(2026, 1, 1)

    @Test
    fun includesAllTimeExactlyOnce() {
        val keys = LeaderboardKeys.forDeletion(from, LocalDate.of(2026, 3, 1))
        assertEquals(1, keys.count { it == "allTime" })
    }

    @Test
    fun includesEveryDayInTheRange() {
        val keys = LeaderboardKeys.forDeletion(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 3))
        assertTrue(keys.containsAll(listOf("2026-10-01", "2026-10-02", "2026-10-03")))
    }

    @Test
    fun includesTheWeeksAndMonthsTheRangeTouches() {
        val keys = LeaderboardKeys.forDeletion(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 2))
        assertTrue(keys.contains("2026-12"))
        assertTrue(keys.contains("2027-01"))
        assertTrue("ISO week across the year change", keys.any { it.matches(Regex("""\d{4}-W\d{2}""")) })
    }

    @Test
    fun hasNoDuplicates() {
        val keys = LeaderboardKeys.forDeletion(from, LocalDate.of(2026, 12, 3))
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun aFullYearStaysSmallEnoughForAFewBatches() {
        val keys = LeaderboardKeys.forDeletion(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 3))
        assertTrue("was ${keys.size}", keys.size in 700..900)
    }

    @Test
    fun anEmptyOrBackwardsRangeStillDeletesAllTime() {
        assertEquals(listOf("allTime"), LeaderboardKeys.forDeletion(LocalDate.of(2026, 5, 2), LocalDate.of(2026, 5, 1)))
    }
}
