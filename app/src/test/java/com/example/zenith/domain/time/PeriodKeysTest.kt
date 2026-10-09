package com.example.zenith.domain.time

import com.example.zenith.domain.model.LeaderboardPeriod
import java.time.LocalDate
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test

class PeriodKeysTest {

    private lateinit var original: Locale

    @Before fun saveLocale() { original = Locale.getDefault() }
    @After fun restoreLocale() { Locale.setDefault(original) }

    @Test
    fun dailyKeyIsIsoDate() {
        assertEquals("2026-10-09", PeriodKeys.daily(LocalDate.of(2026, 10, 9)))
    }

    @Test
    fun monthlyKeyIsYearMonth() {
        assertEquals("2026-10", PeriodKeys.monthly(LocalDate.of(2026, 10, 9)))
    }

    @Test
    fun lateDecemberAndEarlyJanuaryDoNotCollide() {
        // Old pattern produced 2026-W01 for both of these in the US locale.
        assertNotEquals(
            PeriodKeys.weekly(LocalDate.of(2026, 12, 28)),
            PeriodKeys.weekly(LocalDate.of(2026, 1, 2))
        )
    }

    @Test
    fun isoWeekAcrossNewYear() {
        assertEquals("2026-W53", PeriodKeys.weekly(LocalDate.of(2026, 12, 28)))
        assertEquals("2026-W53", PeriodKeys.weekly(LocalDate.of(2027, 1, 1)))
        assertEquals("2027-W01", PeriodKeys.weekly(LocalDate.of(2027, 1, 4)))
        assertEquals("2026-W01", PeriodKeys.weekly(LocalDate.of(2026, 1, 2)))
    }

    @Test
    fun keysAreIndependentOfDefaultLocale() {
        val date = LocalDate.of(2026, 12, 30)
        val keys = listOf(Locale.US, Locale.UK, Locale.GERMANY, Locale.forLanguageTag("ar-SA"), Locale.forLanguageTag("hi-IN"))
            .map { Locale.setDefault(it); Triple(PeriodKeys.daily(date), PeriodKeys.weekly(date), PeriodKeys.monthly(date)) }
        assertEquals(1, keys.toSet().size)
    }

    @Test
    fun weekStartIsMonday() {
        assertEquals(LocalDate.of(2026, 10, 5), PeriodKeys.weekStart(LocalDate.of(2026, 10, 9)))
        assertEquals(LocalDate.of(2026, 10, 5), PeriodKeys.weekStart(LocalDate.of(2026, 10, 5)))
        assertEquals(LocalDate.of(2026, 10, 5), PeriodKeys.weekStart(LocalDate.of(2026, 10, 11)))
    }

    @Test
    fun leaderboardKeysFollowTheGivenDate() {
        val friday = LocalDate.of(2026, 10, 9)
        assertEquals("2026-10-09", PeriodKeys.leaderboardKey(LeaderboardPeriod.DAILY, friday))
        assertEquals("2026-W41", PeriodKeys.leaderboardKey(LeaderboardPeriod.WEEKLY, friday))
        assertEquals("2026-10", PeriodKeys.leaderboardKey(LeaderboardPeriod.MONTHLY, friday))
        assertEquals("allTime", PeriodKeys.leaderboardKey(LeaderboardPeriod.ALL_TIME, friday))
        // the key changes with the date, so a screen left open past midnight can re-subscribe
        assertNotEquals(
            PeriodKeys.leaderboardKey(LeaderboardPeriod.DAILY, friday),
            PeriodKeys.leaderboardKey(LeaderboardPeriod.DAILY, friday.plusDays(1))
        )
    }
}
