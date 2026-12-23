package com.example.zenith.domain.time

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

// secondsOn feeds Focus mode's live goal bar: the part of a running session that falls on one
// day, split exactly as finalize will save it, so the bar does not jump when the session is saved.
class SessionSplitterSecondsOnTest {

    private val kolkata = ZoneId.of("Asia/Kolkata")

    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi, s), kolkata).toInstant().toEpochMilli()

    private val oct9: LocalDate = LocalDate.of(2026, 10, 9)
    private val oct10: LocalDate = LocalDate.of(2026, 10, 10)

    @Test
    fun noIntervalsIsZero() {
        assertEquals(0, SessionSplitter.secondsOn(emptyList(), kolkata, oct9))
    }

    @Test
    fun aSessionInsideTheDayCountsInFull() {
        val intervals = listOf(RunInterval(ms(2026, 10, 9, 9, 0), ms(2026, 10, 9, 9, 25, 30)))
        assertEquals(25 * 60 + 30, SessionSplitter.secondsOn(intervals, kolkata, oct9))
    }

    @Test
    fun pausedGapsAreNotCounted() {
        val intervals = listOf(
            RunInterval(ms(2026, 10, 9, 9, 0), ms(2026, 10, 9, 9, 10)),
            RunInterval(ms(2026, 10, 9, 10, 0), ms(2026, 10, 9, 10, 5))
        )
        assertEquals(15 * 60, SessionSplitter.secondsOn(intervals, kolkata, oct9))
    }

    @Test
    fun onlyThePartAfterMidnightCountsForTheNewDay() {
        val intervals = listOf(RunInterval(ms(2026, 10, 9, 23, 50), ms(2026, 10, 10, 0, 20)))
        assertEquals(20 * 60, SessionSplitter.secondsOn(intervals, kolkata, oct10))
        assertEquals(10 * 60, SessionSplitter.secondsOn(intervals, kolkata, oct9))
    }

    @Test
    fun aDayTheSessionNeverTouchedIsZero() {
        val intervals = listOf(RunInterval(ms(2026, 10, 9, 9, 0), ms(2026, 10, 9, 10, 0)))
        assertEquals(0, SessionSplitter.secondsOn(intervals, kolkata, oct10))
    }

    @Test
    fun itAgreesWithTheSegmentsFinalizeSaves() {
        val intervals = listOf(
            RunInterval(ms(2026, 10, 9, 23, 40, 0) + 400, ms(2026, 10, 9, 23, 55, 0)),
            RunInterval(ms(2026, 10, 9, 23, 58, 0), ms(2026, 10, 10, 1, 2, 3) + 700)
        )
        val segments = SessionSplitter.split(intervals, kolkata)
        for (segment in segments) {
            assertEquals(segment.seconds, SessionSplitter.secondsOn(intervals, kolkata, segment.date))
        }
    }
}
