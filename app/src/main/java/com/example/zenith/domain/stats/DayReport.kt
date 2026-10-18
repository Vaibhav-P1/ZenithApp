package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import java.time.LocalDate

/** Everything the Analytics "Day" tab shows for one local day. */
data class DayReport(
    val date: LocalDate,
    val totalSeconds: Int,
    val sessions: List<StudySession>,        // newest first
    val averageSeconds: Int,
    val longestSeconds: Int,
    val subjects: List<SubjectTotal>,        // largest first
    val goalSeconds: Int,
    val previousDaySeconds: Int
) {
    val goalMet: Boolean get() = goalSeconds > 0 && totalSeconds >= goalSeconds
    val overGoalSeconds: Int get() = if (goalMet) totalSeconds - goalSeconds else 0
    val remainingSeconds: Int get() = if (goalSeconds > 0 && !goalMet) goalSeconds - totalSeconds else 0
}

/** One cell of the seven-day strip. */
data class StripDay(val date: LocalDate, val seconds: Int, val goalMet: Boolean)

object DayReports {

    fun build(all: List<StudySession>, date: LocalDate, goalSeconds: Int): DayReport {
        val key = date.toString()
        val sessions = all.filter { it.date == key }.sortedByDescending { it.startTime }
        val total = sessions.sumOf { it.durationSeconds }
        return DayReport(
            date = date,
            totalSeconds = total,
            sessions = sessions,
            averageSeconds = if (sessions.isEmpty()) 0 else total / sessions.size,
            longestSeconds = sessions.maxOfOrNull { it.durationSeconds } ?: 0,
            subjects = PeriodTotals.bySubject(all, date, date),
            goalSeconds = goalSeconds,
            previousDaySeconds = PeriodTotals.secondsBetween(all, date.minusDays(1), date.minusDays(1))
        )
    }

    /** The [days] days ending [today], oldest first, each flagged when it reached the goal. */
    fun strip(all: List<StudySession>, today: LocalDate, goalSeconds: Int, days: Int = 7): List<StripDay> {
        val totals = all.groupBy { it.date }.mapValues { (_, rows) -> rows.sumOf { it.durationSeconds } }
        return (days - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            val seconds = totals[date.toString()] ?: 0
            StripDay(date, seconds, goalSeconds > 0 && seconds >= goalSeconds)
        }
    }
}
