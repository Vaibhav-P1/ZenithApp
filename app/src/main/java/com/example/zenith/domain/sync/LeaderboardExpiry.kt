package com.example.zenith.domain.sync

import com.example.zenith.domain.model.LeaderboardPeriod
import com.example.zenith.domain.time.PeriodKeys
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

// When a leaderboard entry may be discarded. Metadata only: the app does not depend on any
// server-side cleanup. (Firestore TTL needs billing and is not available on the Spark plan; the
// field is written so that new entries could be expired if the project ever enables TTL.)
// Computed in UTC from the period, so it does not depend on the device zone or locale.
object LeaderboardExpiry {

    fun expireAt(period: LeaderboardPeriod, date: LocalDate): Instant? = when (period) {
        LeaderboardPeriod.DAILY ->
            midnightUtc(date.plusDays(1).plusDays(8))
        LeaderboardPeriod.WEEKLY ->
            midnightUtc(PeriodKeys.weekStart(date).plusDays(7).plusDays(42))
        // 12 months, not more: firestore.rules refuses an expireAt 400 or more days away, and the
        // start of a month plus 13 months is at most 397 days (one refused entry fails the whole batch).
        LeaderboardPeriod.MONTHLY ->
            midnightUtc(date.withDayOfMonth(1).plusMonths(1).plusMonths(12))
        LeaderboardPeriod.ALL_TIME -> null
    }

    private fun midnightUtc(date: LocalDate): Instant = date.atStartOfDay(ZoneOffset.UTC).toInstant()
}
