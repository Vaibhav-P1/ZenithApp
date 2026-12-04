package com.example.zenith.domain.stats

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonthWindowTest {

    private val today = LocalDate.of(2026, 12, 4)

    @Test
    fun currentMonthRunsFromTheFirstToToday() {
        val w = MonthWindow.of(YearMonth.of(2026, 12), today, earliest = YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 12, 1), w.start)
        assertEquals(today, w.end)
        assertEquals(4, w.daysCounted)
        assertTrue(w.isCurrent)
        assertFalse(w.canGoForward)
        assertTrue(w.canGoBack)
    }

    @Test
    fun pastMonthIsTheWholeMonth() {
        val w = MonthWindow.of(YearMonth.of(2026, 9), today, earliest = YearMonth.of(2026, 6))
        assertEquals(LocalDate.of(2026, 9, 1), w.start)
        assertEquals(LocalDate.of(2026, 9, 30), w.end)
        assertEquals(30, w.daysCounted)
        assertFalse(w.isCurrent)
        assertTrue(w.canGoForward)
        assertTrue(w.canGoBack)
    }

    @Test
    fun leapFebruaryHas29Days() {
        val w = MonthWindow.of(YearMonth.of(2028, 2), LocalDate.of(2028, 5, 1), earliest = YearMonth.of(2027, 1))
        assertEquals(LocalDate.of(2028, 2, 29), w.end)
        assertEquals(29, w.daysCounted)
    }

    @Test
    fun previousMonthCrossesTheYear() {
        val w = MonthWindow.of(YearMonth.of(2026, 1), today, earliest = YearMonth.of(2025, 1))
        assertEquals(YearMonth.of(2025, 12), w.previous)
    }

    @Test
    fun cannotGoBackBeforeTheFirstMonthWithData() {
        val w = MonthWindow.of(YearMonth.of(2026, 6), today, earliest = YearMonth.of(2026, 6))
        assertFalse(w.canGoBack)
    }

    @Test
    fun noDataMeansOnlyTheCurrentMonth() {
        val w = MonthWindow.of(YearMonth.of(2026, 12), today, earliest = null)
        assertFalse(w.canGoBack)
        assertFalse(w.canGoForward)
    }

    @Test
    fun aMonthAfterTheCurrentOneIsClampedToTheCurrentMonth() {
        val w = MonthWindow.of(YearMonth.of(2027, 3), today, earliest = YearMonth.of(2026, 6))
        assertEquals(YearMonth.of(2026, 12), w.month)
        assertEquals(today, w.end)
    }

    @Test
    fun aMonthBeforeTheFirstDataIsClampedToTheFirstMonth() {
        val w = MonthWindow.of(YearMonth.of(2020, 1), today, earliest = YearMonth.of(2026, 6))
        assertEquals(YearMonth.of(2026, 6), w.month)
        assertFalse(w.canGoBack)
    }

    @Test
    fun earliestAfterTodayStillShowsTheCurrentMonth() {
        // A clock that jumped back must not leave the picker stuck in the future.
        val w = MonthWindow.of(YearMonth.of(2026, 12), today, earliest = YearMonth.of(2027, 2))
        assertEquals(YearMonth.of(2026, 12), w.month)
        assertFalse(w.canGoBack)
        assertFalse(w.canGoForward)
    }

    @Test
    fun earliestMonthIsTheOldestSessionDate() {
        assertEquals(YearMonth.of(2026, 3), MonthWindow.earliestOf(listOf("2026-07-01", "2026-03-15", "2026-11-30")))
        assertEquals(null, MonthWindow.earliestOf(emptyList()))
    }
}
