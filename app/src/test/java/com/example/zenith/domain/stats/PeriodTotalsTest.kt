package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodTotalsTest {

    private fun row(date: String, seconds: Int, category: String = "DSA") = StudySession(
        category = category, durationSeconds = seconds, startTime = 1_000, endTime = 1_000 + seconds * 1000L,
        date = date, ownerUid = "u"
    )

    private val monday = LocalDate.of(2026, 10, 12)
    private val sunday = LocalDate.of(2026, 10, 18)

    @Test
    fun secondsBetweenIncludesBothEndsAndNothingOutside() {
        val sessions = listOf(
            row("2026-10-11", 999),
            row("2026-10-12", 60),
            row("2026-10-18", 40),
            row("2026-10-19", 999)
        )
        assertEquals(100, PeriodTotals.secondsBetween(sessions, monday, sunday))
    }

    @Test
    fun secondsBetweenEmptyIsZero() {
        assertEquals(0, PeriodTotals.secondsBetween(emptyList(), monday, sunday))
    }

    @Test
    fun bySubjectSumsPerSubjectLargestFirstWithinRange() {
        val sessions = listOf(
            row("2026-10-12", 600, "OS"),
            row("2026-10-13", 1200, "DSA"),
            row("2026-10-14", 300, "OS"),
            row("2026-10-20", 5000, "Dev")
        )
        val result = PeriodTotals.bySubject(sessions, monday, sunday)
        assertEquals(listOf("DSA" to 1200, "OS" to 900), result.map { it.category to it.seconds })
    }

    @Test
    fun bySubjectEmptyWhenNothingInRange() {
        assertTrue(PeriodTotals.bySubject(listOf(row("2026-09-01", 60)), monday, sunday).isEmpty())
    }

    @Test
    fun previousWeekIsTheSevenDaysBeforeThisWeeksMonday() {
        val (from, to) = PeriodTotals.previousWeek(monday)
        assertEquals(LocalDate.of(2026, 10, 5), from)
        assertEquals(LocalDate.of(2026, 10, 11), to)
    }

    @Test
    fun previousMonthIsTheWholeCalendarMonthBefore() {
        val (from, to) = PeriodTotals.previousMonth(LocalDate.of(2026, 10, 17))
        assertEquals(LocalDate.of(2026, 9, 1), from)
        assertEquals(LocalDate.of(2026, 9, 30), to)
    }

    @Test
    fun previousMonthCrossesTheYearAndKnowsLeapFebruary() {
        val jan = PeriodTotals.previousMonth(LocalDate.of(2026, 1, 5))
        assertEquals(LocalDate.of(2025, 12, 1) to LocalDate.of(2025, 12, 31), jan)
        val mar = PeriodTotals.previousMonth(LocalDate.of(2028, 3, 31))
        assertEquals(LocalDate.of(2028, 2, 1) to LocalDate.of(2028, 2, 29), mar)
    }

    @Test
    fun goalMetDaysCountsDaysWhoseTotalReachesTheGoal() {
        val sessions = listOf(
            row("2026-10-01", 1800), row("2026-10-01", 1800), // 3600 on the 1st: met
            row("2026-10-02", 3599),                           // one second short
            row("2026-10-03", 7200),                           // met
            row("2026-11-01", 9999)                            // outside the range
        )
        val met = PeriodTotals.goalMetDays(sessions, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), 3600)
        assertEquals(2, met)
    }

    @Test
    fun goalMetDaysWithNoGoalCountsNothing() {
        assertEquals(0, PeriodTotals.goalMetDays(listOf(row("2026-10-01", 5000)), monday, sunday, 0))
    }

    @Test
    fun dailyAverageDividesByDaysSoFar() {
        assertEquals(6840, PeriodTotals.dailyAverage(116_280, 17))
        assertEquals(0, PeriodTotals.dailyAverage(500, 0))
    }
}
