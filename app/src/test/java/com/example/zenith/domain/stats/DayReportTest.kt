package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DayReportTest {

    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 10, 19)

    private fun s(date: LocalDate, hour: Int, minute: Int, minutes: Int, category: String = "DSA", note: String = "") =
        StudySession(
            category = category,
            durationSeconds = minutes * 60,
            startTime = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli(),
            endTime = date.atTime(hour, minute).plusMinutes(minutes.toLong()).atZone(zone).toInstant().toEpochMilli(),
            note = note,
            date = date.toString()
        )

    private val all = listOf(
        s(day, 8, 10, 35, "DSA"),
        s(day, 11, 30, 22, "Dev", note = "arrays"),
        s(day, 14, 5, 15, "DSA"),
        s(day.minusDays(1), 9, 0, 50, "DSA"),
        s(day.minusDays(2), 9, 0, 70, "OS")
    )

    // ── report ───────────────────────────────────────────────────────────

    @Test fun totalsOnlyCountTheChosenDay() {
        val r = DayReports.build(all, day, goalSeconds = 3600)
        assertEquals(72 * 60, r.totalSeconds)
        assertEquals(3, r.sessions.size)
    }

    @Test fun sessionsAreNewestFirst() {
        val r = DayReports.build(all, day, 3600)
        assertEquals(listOf(14, 11, 8), r.sessions.map { (it.startTime / 3_600_000 % 24).toInt() })
    }

    @Test fun averageAndLongestComeFromTheDaysSessions() {
        val r = DayReports.build(all, day, 3600)
        assertEquals(24 * 60, r.averageSeconds)
        assertEquals(35 * 60, r.longestSeconds)
    }

    @Test fun subjectsAreLargestFirst() {
        val r = DayReports.build(all, day, 3600)
        assertEquals(listOf(SubjectTotal("DSA", 50 * 60), SubjectTotal("Dev", 22 * 60)), r.subjects)
    }

    @Test fun previousDayTotalIsTheDayBefore() {
        assertEquals(50 * 60, DayReports.build(all, day, 3600).previousDaySeconds)
    }

    @Test fun goalMetAndHowFarOver() {
        val r = DayReports.build(all, day, goalSeconds = 60 * 60)
        assertTrue(r.goalMet)
        assertEquals(12 * 60, r.overGoalSeconds)
        assertEquals(0, r.remainingSeconds)
    }

    @Test fun goalNotMetShowsWhatIsLeft() {
        val r = DayReports.build(all, day.minusDays(1), goalSeconds = 60 * 60)
        assertFalse(r.goalMet)
        assertEquals(10 * 60, r.remainingSeconds)
        assertEquals(0, r.overGoalSeconds)
    }

    @Test fun noGoalMeansNeverMet() {
        val r = DayReports.build(all, day, goalSeconds = 0)
        assertFalse(r.goalMet)
        assertEquals(0, r.remainingSeconds)
    }

    @Test fun anEmptyDayIsAllZeros() {
        val r = DayReports.build(all, day.plusDays(3), 3600)
        assertEquals(0, r.totalSeconds)
        assertEquals(0, r.averageSeconds)
        assertEquals(0, r.longestSeconds)
        assertTrue(r.sessions.isEmpty())
        assertTrue(r.subjects.isEmpty())
    }

    // ── strip ────────────────────────────────────────────────────────────

    @Test fun stripIsTheLastSevenDaysEndingToday() {
        val strip = DayReports.strip(all, day, 3600)
        assertEquals(7, strip.size)
        assertEquals(day.minusDays(6), strip.first().date)
        assertEquals(day, strip.last().date)
    }

    @Test fun stripMarksDaysThatMetTheGoal() {
        val strip = DayReports.strip(all, day, goalSeconds = 60 * 60).associate { it.date to it.goalMet }
        assertTrue(strip.getValue(day))                   // 72 min
        assertFalse(strip.getValue(day.minusDays(1)))     // 50 min
        assertTrue(strip.getValue(day.minusDays(2)))      // 70 min
        assertFalse(strip.getValue(day.minusDays(5)))     // nothing
    }

    @Test fun stripWithNoGoalMarksNothing() {
        assertTrue(DayReports.strip(all, day, 0).none { it.goalMet })
    }
}
