package com.example.zenith.domain.time

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {

    private val today = LocalDate.of(2026, 10, 9)

    private fun days(vararg back: Long) = back.map { today.minusDays(it) }

    @Test
    fun emptyHistoryHasNoStreak() {
        assertEquals(0, StreakCalculator.current(emptyList(), today))
    }

    @Test
    fun studiedTodayAndPreviousDaysCountsAll() {
        assertEquals(3, StreakCalculator.current(days(0, 1, 2), today))
    }

    @Test
    fun streakStaysAliveBeforeStudyingToday() {
        // Studied yesterday and the day before, nothing yet today.
        assertEquals(2, StreakCalculator.current(days(1, 2), today))
    }

    @Test
    fun missingYesterdayBreaksStreak() {
        assertEquals(0, StreakCalculator.current(days(2, 3), today))
    }

    @Test
    fun gapEndsTheCountedRun() {
        assertEquals(2, StreakCalculator.current(days(0, 1, 3, 4), today))
    }

    @Test
    fun duplicateAndUnsortedDatesAreHandled() {
        assertEquals(2, StreakCalculator.current(days(1, 0, 1, 0), today))
    }

    @Test
    fun futureDatesAreIgnored() {
        assertEquals(1, StreakCalculator.current(listOf(today, today.plusDays(1)), today))
    }

    @Test
    fun longestStreakOfEmptyIsZero() {
        assertEquals(0, StreakCalculator.longest(emptyList()))
    }

    @Test
    fun longestStreakFindsBestRun() {
        val dates = days(0, 1, 5, 6, 7, 8, 12)
        assertEquals(4, StreakCalculator.longest(dates))
    }

    @Test
    fun longestStreakIgnoresDuplicates() {
        assertEquals(2, StreakCalculator.longest(days(0, 0, 1, 1)))
    }

    @Test
    fun longestStreakCrossesMonthAndYearBoundary() {
        val dates = listOf(LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 2))
        assertEquals(3, StreakCalculator.longest(dates))
    }
}
