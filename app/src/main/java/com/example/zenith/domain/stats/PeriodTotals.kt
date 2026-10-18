package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import java.time.LocalDate

data class SubjectTotal(val category: String, val seconds: Int)

// Sums of live sessions over a range of local days. Session dates are ISO "yyyy-MM-dd" strings,
// which sort the same as the dates they name, so a string comparison is a date comparison.
object PeriodTotals {

    fun secondsBetween(sessions: List<StudySession>, from: LocalDate, to: LocalDate): Int =
        inRange(sessions, from, to).sumOf { it.durationSeconds }

    /** Seconds per subject in the range, largest first. */
    fun bySubject(sessions: List<StudySession>, from: LocalDate, to: LocalDate): List<SubjectTotal> =
        inRange(sessions, from, to)
            .groupBy { it.category }
            .map { (category, rows) -> SubjectTotal(category, rows.sumOf { it.durationSeconds }) }
            .sortedByDescending { it.seconds }

    /** The Monday-to-Sunday week before the one starting at [weekStart]. */
    fun previousWeek(weekStart: LocalDate): Pair<LocalDate, LocalDate> =
        weekStart.minusDays(7) to weekStart.minusDays(1)

    /** The whole calendar month before the one containing [date]. */
    fun previousMonth(date: LocalDate): Pair<LocalDate, LocalDate> {
        val start = date.withDayOfMonth(1).minusMonths(1)
        return start to start.withDayOfMonth(start.lengthOfMonth())
    }

    /** How many days in the range reached [goalSeconds]. No goal (0 or less) counts nothing. */
    fun goalMetDays(sessions: List<StudySession>, from: LocalDate, to: LocalDate, goalSeconds: Int): Int {
        if (goalSeconds <= 0) return 0
        return inRange(sessions, from, to)
            .groupBy { it.date }
            .count { (_, rows) -> rows.sumOf { it.durationSeconds } >= goalSeconds }
    }

    /** Average seconds per day over the days so far; 0 before the first day. */
    fun dailyAverage(totalSeconds: Int, days: Int): Int = if (days <= 0) 0 else totalSeconds / days

    private fun inRange(sessions: List<StudySession>, from: LocalDate, to: LocalDate): List<StudySession> {
        val lo = from.toString()
        val hi = to.toString()
        return sessions.filter { it.date >= lo && it.date <= hi }
    }
}
