package com.example.zenith.domain.time

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSplitterTest {

    private val kolkata = ZoneId.of("Asia/Kolkata")
    private val utc = ZoneId.of("UTC")
    private val newYork = ZoneId.of("America/New_York")
    private val lordHowe = ZoneId.of("Australia/Lord_Howe")

    private fun ms(zone: ZoneId, y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi, s), zone).toInstant().toEpochMilli()

    private fun run(start: Long, end: Long) = RunInterval(start, end)

    private fun roundSeconds(totalMs: Long) = ((totalMs + 500) / 1000).toInt()

    @Test
    fun emptyOrZeroLengthIntervalsProduceNoSegments() {
        assertEquals(emptyList<DaySegment>(), SessionSplitter.split(emptyList(), utc))
        val t = ms(utc, 2026, 10, 9, 12, 0)
        assertEquals(emptyList<DaySegment>(), SessionSplitter.split(listOf(run(t, t)), utc))
        assertEquals(emptyList<DaySegment>(), SessionSplitter.split(listOf(run(t, t - 5)), utc))
    }

    @Test
    fun sessionInsideOneDayIsOneSegment() {
        val segs = SessionSplitter.split(
            listOf(run(ms(kolkata, 2026, 10, 9, 9, 0), ms(kolkata, 2026, 10, 9, 10, 30))), kolkata
        )
        assertEquals(1, segs.size)
        assertEquals(LocalDate.of(2026, 10, 9), segs[0].date)
        assertEquals(0, segs[0].index)
        assertEquals(5400, segs[0].seconds)
    }

    @Test
    fun sessionAcrossMidnightSplitsAtLocalMidnight() {
        // 23:50 -> 00:10 in Kolkata: 10 minutes on each local day.
        val segs = SessionSplitter.split(
            listOf(run(ms(kolkata, 2026, 10, 9, 23, 50), ms(kolkata, 2026, 10, 10, 0, 10))), kolkata
        )
        assertEquals(listOf(LocalDate.of(2026, 10, 9), LocalDate.of(2026, 10, 10)), segs.map { it.date })
        assertEquals(listOf(0, 1), segs.map { it.index })
        assertEquals(listOf(600, 600), segs.map { it.seconds })
        assertEquals(ms(kolkata, 2026, 10, 10, 0, 0), segs[0].endMs)
        assertEquals(ms(kolkata, 2026, 10, 10, 0, 0), segs[1].startMs)
    }

    @Test
    fun sameInstantsLandOnDifferentDaysInDifferentZones() {
        val start = ms(utc, 2026, 10, 9, 23, 0)
        val end = ms(utc, 2026, 10, 10, 1, 0)
        assertEquals(2, SessionSplitter.split(listOf(run(start, end)), utc).size)
        // In Kolkata (UTC+5:30) the same two hours are 04:30-06:30 on a single day.
        assertEquals(1, SessionSplitter.split(listOf(run(start, end)), kolkata).size)
    }

    @Test
    fun multiDaySessionGetsOneSegmentPerDay() {
        val segs = SessionSplitter.split(
            listOf(run(ms(utc, 2026, 10, 8, 22, 0), ms(utc, 2026, 10, 10, 2, 0))), utc
        )
        assertEquals(listOf(7200, 86400, 7200), segs.map { it.seconds })
        assertEquals(listOf(0, 1, 2), segs.map { it.index })
    }

    @Test
    fun intervalEndingExactlyAtMidnightHasNoEmptyNextDaySegment() {
        val segs = SessionSplitter.split(
            listOf(run(ms(utc, 2026, 10, 9, 23, 0), ms(utc, 2026, 10, 10, 0, 0))), utc
        )
        assertEquals(1, segs.size)
        assertEquals(LocalDate.of(2026, 10, 9), segs[0].date)
        assertEquals(3600, segs[0].seconds)
    }

    @Test
    fun intervalStartingExactlyAtMidnightBelongsToTheNewDay() {
        val segs = SessionSplitter.split(
            listOf(run(ms(utc, 2026, 10, 10, 0, 0), ms(utc, 2026, 10, 10, 1, 0))), utc
        )
        assertEquals(1, segs.size)
        assertEquals(LocalDate.of(2026, 10, 10), segs[0].date)
    }

    @Test
    fun pausedAcrossMidnightCountsOnlyRunningTimePerDay() {
        val segs = SessionSplitter.split(
            listOf(
                run(ms(utc, 2026, 10, 9, 23, 30), ms(utc, 2026, 10, 9, 23, 50)),
                run(ms(utc, 2026, 10, 10, 0, 20), ms(utc, 2026, 10, 10, 0, 40))
            ), utc
        )
        assertEquals(listOf(1200, 1200), segs.map { it.seconds })
        assertEquals(listOf(LocalDate.of(2026, 10, 9), LocalDate.of(2026, 10, 10)), segs.map { it.date })
    }

    @Test
    fun severalIntervalsOnTheSameDayShareOneSegment() {
        val segs = SessionSplitter.split(
            listOf(
                run(ms(utc, 2026, 10, 9, 9, 0), ms(utc, 2026, 10, 9, 9, 30)),
                run(ms(utc, 2026, 10, 9, 10, 0), ms(utc, 2026, 10, 9, 10, 15))
            ), utc
        )
        assertEquals(1, segs.size)
        assertEquals(2700, segs[0].seconds)
        assertEquals(ms(utc, 2026, 10, 9, 9, 0), segs[0].startMs)
        assertEquals(ms(utc, 2026, 10, 9, 10, 15), segs[0].endMs)
    }

    @Test
    fun springForwardDayIsTwentyThreeHoursInNewYork() {
        // 2026-03-08: clocks jump 02:00 -> 03:00, so the local day lasts 23 hours.
        val segs = SessionSplitter.split(
            listOf(run(ms(newYork, 2026, 3, 8, 0, 0), ms(newYork, 2026, 3, 9, 0, 0))), newYork
        )
        assertEquals(1, segs.size)
        assertEquals(23 * 3600, segs[0].seconds)
    }

    @Test
    fun sessionCrossingSpringForwardMidnightCountsRealElapsedTime() {
        // 23:00 EST on Mar 7 -> 04:00 EDT on Mar 8: 1 h on Mar 7, then 00:00-04:00 wall = 3 h real on Mar 8.
        val segs = SessionSplitter.split(
            listOf(run(ms(newYork, 2026, 3, 7, 23, 0), ms(newYork, 2026, 3, 8, 4, 0))), newYork
        )
        assertEquals(listOf(3600, 3 * 3600), segs.map { it.seconds })
    }

    @Test
    fun fallBackDayIsTwentyFiveHoursInNewYork() {
        // 2026-11-01: clocks go back 02:00 -> 01:00, so the local day lasts 25 hours.
        val segs = SessionSplitter.split(
            listOf(run(ms(newYork, 2026, 11, 1, 0, 0), ms(newYork, 2026, 11, 2, 0, 0))), newYork
        )
        assertEquals(1, segs.size)
        assertEquals(25 * 3600, segs[0].seconds)
    }

    @Test
    fun sessionRepeatingTheAmbiguousHourIsNotDoubleCountedOrLost() {
        // 00:30 EDT -> 03:30 EST on Nov 1 spans the repeated 01:00-02:00 hour: 4 real hours.
        val segs = SessionSplitter.split(
            listOf(run(ms(newYork, 2026, 11, 1, 0, 30), ms(newYork, 2026, 11, 1, 3, 30))), newYork
        )
        val realSeconds = Duration.ofMillis(ms(newYork, 2026, 11, 1, 3, 30) - ms(newYork, 2026, 11, 1, 0, 30)).seconds
        assertEquals(1, segs.size)
        assertEquals(realSeconds.toInt(), segs[0].seconds)
        assertEquals(4 * 3600, segs[0].seconds)
    }

    @Test
    fun lordHoweThirtyMinuteDstShiftDayIsTwentyThreeAndAHalfHours() {
        // 2026-10-04: Lord Howe moves clocks forward by 30 minutes.
        val dayStart = ms(lordHowe, 2026, 10, 4, 0, 0)
        val dayEnd = ms(lordHowe, 2026, 10, 5, 0, 0)
        val segs = SessionSplitter.split(listOf(run(dayStart, dayEnd)), lordHowe)
        assertEquals(1, segs.size)
        assertEquals(((dayEnd - dayStart) / 1000).toInt(), segs[0].seconds)
        assertEquals(23 * 3600 + 1800, segs[0].seconds)
    }

    @Test
    fun noDstZoneHasFixedLengthDays() {
        val segs = SessionSplitter.split(
            listOf(run(ms(kolkata, 2026, 3, 8, 0, 0), ms(kolkata, 2026, 3, 9, 0, 0))), kolkata
        )
        assertEquals(24 * 3600, segs[0].seconds)
    }

    @Test
    fun cumulativeRoundingKeepsTheTotalExact() {
        // 700 ms before midnight + 800 ms after: independent rounding would give 1 + 1 = 2 only by luck;
        // the cumulative rule guarantees the sum equals round(1500 ms) = 2.
        val midnight = ms(utc, 2026, 10, 10, 0, 0)
        val segs = SessionSplitter.split(listOf(run(midnight - 700, midnight + 800)), utc)
        assertEquals(2, segs.sumOf { it.seconds })
        assertEquals(listOf(1, 1), segs.map { it.seconds })
    }

    @Test
    fun segmentsThatRoundToZeroSecondsAreDroppedAndTotalIsStillExact() {
        val midnight = ms(utc, 2026, 10, 10, 0, 0)
        val segs = SessionSplitter.split(listOf(run(midnight - 400, midnight + 1100)), utc)
        assertEquals(1, segs.size)
        assertEquals(0, segs[0].index)
        assertEquals(LocalDate.of(2026, 10, 10), segs[0].date)
        assertEquals(roundSeconds(1500), segs.sumOf { it.seconds })
    }

    @Test
    fun propertyTotalSecondsAlwaysEqualRoundedElapsedTime() {
        val zones = listOf(utc, kolkata, newYork, lordHowe, ZoneId.of("Pacific/Auckland"), ZoneId.of("Asia/Kathmandu"))
        val rnd = Random(42)
        repeat(600) {
            val zone = zones[rnd.nextInt(zones.size)]
            var cursor = ms(zone, 2026, 1, 1, 0, 0) + rnd.nextInt(300) * 86_400_000L / 2 + rnd.nextInt(86_400_000)
            val intervals = (0 until 1 + rnd.nextInt(5)).map {
                val start = cursor + rnd.nextInt(3_600_000)
                val end = start + 1 + rnd.nextInt(40 * 3_600_000)
                cursor = end
                run(start, end)
            }
            val totalMs = intervals.sumOf { it.endMs - it.startMs }
            val segs = SessionSplitter.split(intervals, zone)

            assertEquals("zone=$zone intervals=$intervals", roundSeconds(totalMs), segs.sumOf { it.seconds })
            assertTrue(segs.all { it.seconds > 0 })
            assertEquals(segs.indices.toList(), segs.map { it.index })
            assertEquals(segs.map { it.date }.sorted(), segs.map { it.date })
            assertEquals(segs.size, segs.map { it.date }.toSet().size)
            segs.forEach { seg ->
                val startDay = java.time.Instant.ofEpochMilli(seg.startMs).atZone(zone).toLocalDate()
                assertEquals(seg.date, startDay)
                val lastMs = java.time.Instant.ofEpochMilli(seg.endMs - 1).atZone(zone).toLocalDate()
                assertEquals(seg.date, lastMs)
            }
            assertEquals(totalMs, segs.sumOf { it.durationMs })
        }
    }
}
