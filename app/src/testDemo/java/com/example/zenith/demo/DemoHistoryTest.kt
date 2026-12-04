package com.example.zenith.demo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemoHistoryTest {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 4, 18, 30, 0, 0, zone)
    private val today = now.toLocalDate()
    private fun data() = DemoHistory.generate(now.toInstant().toEpochMilli(), zone)

    private fun localDate(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    @Test
    fun sameInputGivesTheSameHistory() {
        assertEquals(data(), data())
    }

    @Test
    fun coversAboutSixMonthsAndNothingInTheFuture() {
        val sessions = data().sessions
        val first = sessions.minOf { LocalDate.parse(it.date) }
        assertTrue("starts about six months back: $first", first <= today.minusDays(170))
        assertTrue(sessions.all { it.endTime <= now.toInstant().toEpochMilli() })
    }

    @Test
    fun everySessionStaysInsideItsOwnDay() {
        data().sessions.forEach {
            assertEquals(it.date, localDate(it.startTime).toString())
            assertEquals(it.date, localDate(it.endTime).toString())
            assertEquals(it.durationSeconds.toLong(), (it.endTime - it.startTime) / 1000)
            assertTrue(it.durationSeconds in 15 * 60..120 * 60)
        }
    }

    @Test
    fun sessionsOnADayDoNotOverlap() {
        data().sessions.groupBy { it.date }.values.forEach { day ->
            day.sortedBy { it.startTime }.zipWithNext().forEach { (a, b) -> assertTrue(a.endTime <= b.startTime) }
        }
    }

    @Test
    fun theCurrentStreakIsLong() {
        val days = data().sessions.map { it.date }.toSet()
        // Every day of the last six weeks before today has a session.
        (1L..42L).forEach { back -> assertTrue("gap ${today.minusDays(back)}", today.minusDays(back).toString() in days) }
    }

    @Test
    fun theGoalIsMetOnMostStudyDays() {
        val data = data()
        val totals = data.sessions.groupBy { it.date }.mapValues { (_, rows) -> rows.sumOf { it.durationSeconds } }
        val met = totals.count { it.value >= data.goalMinutes * 60 }
        assertTrue("met $met of ${totals.size}", met >= totals.size * 0.65)
    }

    @Test
    fun rowsBelongToTheDemoAccountAndAreAlreadyBackedUp() {
        val sessions = data().sessions
        assertTrue(sessions.all { it.ownerUid == DemoAccount.UID && it.zoneId == zone.id && it.syncedAt == it.updatedAt })
        assertEquals(sessions.size, sessions.map { it.clientSessionId to it.segmentIndex }.toSet().size)
    }

    @Test
    fun usesTheCustomSubjectsAndWritesSomeNotes() {
        val data = data()
        val used = data.sessions.map { it.category }.toSet()
        assertTrue(used.containsAll(data.customSubjects))
        assertTrue(data.sessions.count { it.note.isNotBlank() } >= 20)
    }

    @Test
    fun laterMonthsStudyMoreThanEarlierOnes() {
        val byMonth = data().sessions.groupBy { it.date.take(7) }.mapValues { (_, r) -> r.sumOf { it.durationSeconds } }
        val months = byMonth.keys.sorted()
        // the oldest (partial) month and the current one are left out
        val full = months.drop(1).dropLast(1)
        assertTrue(byMonth.getValue(full.last()) > byMonth.getValue(full.first()))
    }
}
