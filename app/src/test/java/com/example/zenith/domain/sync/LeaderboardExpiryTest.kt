package com.example.zenith.domain.sync

import com.example.zenith.domain.model.LeaderboardPeriod
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class LeaderboardExpiryTest {

    private lateinit var zone: TimeZone
    private lateinit var locale: Locale

    @Before fun save() { zone = TimeZone.getDefault(); locale = Locale.getDefault() }
    @After fun restore() { TimeZone.setDefault(zone); Locale.setDefault(locale) }

    private fun at(y: Int, m: Int, d: Int) = Instant.parse("%04d-%02d-%02dT00:00:00Z".format(y, m, d))

    @Test
    fun dailyEntriesExpireEightDaysAfterTheDayEnds() {
        // Oct 9 ends at Oct 10 00:00 UTC, +8 days
        assertEquals(at(2026, 10, 18), LeaderboardExpiry.expireAt(LeaderboardPeriod.DAILY, LocalDate.of(2026, 10, 9)))
    }

    @Test
    fun weeklyEntriesExpireSixWeeksAfterTheIsoWeekEnds() {
        // Week Mon Oct 5 - Sun Oct 11 ends Oct 12 00:00 UTC, +42 days
        assertEquals(at(2026, 11, 23), LeaderboardExpiry.expireAt(LeaderboardPeriod.WEEKLY, LocalDate.of(2026, 10, 9)))
        assertEquals(at(2026, 11, 23), LeaderboardExpiry.expireAt(LeaderboardPeriod.WEEKLY, LocalDate.of(2026, 10, 5)))
        assertEquals(at(2026, 11, 23), LeaderboardExpiry.expireAt(LeaderboardPeriod.WEEKLY, LocalDate.of(2026, 10, 11)))
    }

    @Test
    fun weekFiftyThreeAcrossNewYear() {
        // ISO week Dec 28 2026 - Jan 3 2027 ends Jan 4 2027, +42 days
        assertEquals(at(2027, 2, 15), LeaderboardExpiry.expireAt(LeaderboardPeriod.WEEKLY, LocalDate.of(2026, 12, 30)))
        assertEquals(at(2027, 2, 15), LeaderboardExpiry.expireAt(LeaderboardPeriod.WEEKLY, LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun monthlyEntriesExpireTwelveMonthsAfterTheMonthEnds() {
        assertEquals(at(2027, 11, 1), LeaderboardExpiry.expireAt(LeaderboardPeriod.MONTHLY, LocalDate.of(2026, 10, 9)))
        assertEquals(at(2028, 1, 1), LeaderboardExpiry.expireAt(LeaderboardPeriod.MONTHLY, LocalDate.of(2026, 12, 31)))
        assertEquals(at(2028, 2, 1), LeaderboardExpiry.expireAt(LeaderboardPeriod.MONTHLY, LocalDate.of(2027, 1, 31)))
    }

    // Regression: firestore.rules (validExpiry) refuses an expireAt 400 days or more after the server
    // time, and one refused entry fails the whole four-period batch. The old monthly value (13 months
    // after the month ends) was over the limit on all but the last few days of every month, so no
    // leaderboard total reached the cloud. Checked from the earliest server time a local date can
    // have (UTC+14), on every day of several years, for every period.
    @Test
    fun everyExpiryIsInTheFutureAndWithinTheRulesLimitOnEveryDay() {
        var date = LocalDate.of(2026, 1, 1)
        while (date.isBefore(LocalDate.of(2030, 1, 1))) {
            val earliestServerTime = date.atStartOfDay(java.time.ZoneOffset.ofHours(14)).toInstant()
            val latestServerTime = date.plusDays(1).atStartOfDay(java.time.ZoneOffset.ofHours(-12)).toInstant()
            LeaderboardPeriod.values().forEach { period ->
                val expireAt = LeaderboardExpiry.expireAt(period, date) ?: return@forEach
                val limit = earliestServerTime.plus(java.time.Duration.ofDays(RULES_MAX_EXPIRY_DAYS))
                org.junit.Assert.assertTrue("$period on $date: $expireAt is not before $limit", expireAt.isBefore(limit))
                org.junit.Assert.assertTrue("$period on $date: $expireAt is not in the future", expireAt.isAfter(latestServerTime))
            }
            date = date.plusDays(1)
        }
    }

    private companion object {
        /** The app stays under 400 days on purpose: firebase/firestore.rules validExpiry allows 450 (room for old app versions). */
        const val RULES_MAX_EXPIRY_DAYS = 400L
    }

    @Test
    fun allTimeNeverExpires() {
        assertNull(LeaderboardExpiry.expireAt(LeaderboardPeriod.ALL_TIME, LocalDate.of(2026, 10, 9)))
    }

    @Test
    fun resultDoesNotDependOnTheDeviceZoneOrLocale() {
        val date = LocalDate.of(2026, 12, 31)
        val expected = LeaderboardPeriod.values().map { LeaderboardExpiry.expireAt(it, date) }
        listOf("Pacific/Auckland", "America/Los_Angeles", "Asia/Kolkata").forEach { id ->
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            Locale.setDefault(Locale.forLanguageTag("ar-SA"))
            assertEquals(expected, LeaderboardPeriod.values().map { LeaderboardExpiry.expireAt(it, date) })
        }
    }
}
