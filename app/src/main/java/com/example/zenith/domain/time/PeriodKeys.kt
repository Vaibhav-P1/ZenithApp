package com.example.zenith.domain.time

import com.example.zenith.domain.model.LeaderboardPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// Locale-independent period keys shared by every user. Weeks are ISO-8601
// (Monday start, week-based year), so late December / early January never collide.
object PeriodKeys {

    fun daily(date: LocalDate): String =
        "%04d-%02d-%02d".format(Locale.ROOT, date.year, date.monthValue, date.dayOfMonth)

    fun monthly(date: LocalDate): String =
        "%04d-%02d".format(Locale.ROOT, date.year, date.monthValue)

    fun weekly(date: LocalDate): String {
        val year = date.get(IsoFields.WEEK_BASED_YEAR)
        val week = date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        return "%04d-W%02d".format(Locale.ROOT, year, week)
    }

    /** Leaderboard document id for [period] on [date]; all-time has a single fixed document. */
    fun leaderboardKey(period: LeaderboardPeriod, date: LocalDate): String = when (period) {
        LeaderboardPeriod.DAILY    -> daily(date)
        LeaderboardPeriod.WEEKLY   -> weekly(date)
        LeaderboardPeriod.MONTHLY  -> monthly(date)
        LeaderboardPeriod.ALL_TIME -> "allTime"
    }

    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
}
