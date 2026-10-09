package com.example.zenith.domain.time

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// A clock whose "now" moves with the test scheduler's virtual time, so delays in the code
// under test advance wall time. The zone and a wall-clock jump can be changed mid-test.
@OptIn(ExperimentalCoroutinesApi::class)
private class VirtualClock(
    private val scheduler: TestCoroutineScheduler,
    private val baseWallMs: Long,
    var zone: ZoneId
) : TimeSource {
    var jumpMs = 0L
    override fun wallMs() = baseWallMs + scheduler.currentTime + jumpMs
    override fun elapsedRealtimeMs() = scheduler.currentTime
    override fun bootCount() = 1
    override fun zoneId() = zone
}

@OptIn(ExperimentalCoroutinesApi::class)
class CurrentDateTest {

    private val utc = ZoneId.of("UTC")
    private val minute = 60_000L
    private val hour = 60 * minute

    private fun wall(zone: ZoneId, y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi, s), zone).toInstant().toEpochMilli()

    private fun kotlinx.coroutines.test.TestScope.collect(
        clock: VirtualClock, seen: MutableList<LocalDate>
    ) = launch(UnconfinedTestDispatcher(testScheduler)) {
        TimeSourceCurrentDate(clock).today.toList(seen)
    }

    @Test
    fun nowReadsTheLocalDateInTheCurrentZone() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 23, 30), utc)
        val source = TimeSourceCurrentDate(clock)
        assertEquals(LocalDate.of(2026, 10, 9), source.now())
        clock.zone = ZoneId.of("Asia/Kolkata")            // 23:30 UTC is already the next day there
        assertEquals(LocalDate.of(2026, 10, 10), source.now())
    }

    @Test
    fun emitsTheCurrentDateImmediately() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 12, 0), utc)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 10, 9)), seen)
        job.cancel()
    }

    @Test
    fun emitsTheNextDateRightAtLocalMidnight() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 23, 59, 30), utc)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()

        advanceTimeBy(29_000); runCurrent()
        assertEquals(1, seen.size)                          // still before midnight
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf(LocalDate.of(2026, 10, 9), LocalDate.of(2026, 10, 10)), seen)
        job.cancel()
    }

    @Test
    fun doesNotEmitAgainDuringTheDay() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 8, 0), utc)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()
        advanceTimeBy(6 * hour); runCurrent()
        assertEquals(1, seen.size)
        job.cancel()
    }

    @Test
    fun rollsOverTheMonthTheYearAndTheWeek() = runTest {
        listOf(
            Triple(wall(utc, 2026, 10, 31, 23, 59, 59), LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 1)),
            Triple(wall(utc, 2026, 12, 31, 23, 59, 59), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 1)),
            Triple(wall(utc, 2026, 10, 11, 23, 59, 59), LocalDate.of(2026, 10, 11), LocalDate.of(2026, 10, 12)) // Sunday -> Monday
        ).forEach { (start, before, after) ->
            // virtual time keeps running between scenarios, so start each one from its own wall time
            val clock = VirtualClock(testScheduler, start - testScheduler.currentTime, utc)
            val seen = mutableListOf<LocalDate>()
            val job = collect(clock, seen)
            runCurrent()
            advanceTimeBy(2_000); runCurrent()
            assertEquals(listOf(before, after), seen)
            job.cancel()
        }
    }

    @Test
    fun followsDaylightSavingDaysThatAreNotTwentyFourHours() = runTest {
        val ny = ZoneId.of("America/New_York")
        // 2026-03-08 is a 23 hour local day (spring forward).
        val clock = VirtualClock(testScheduler, wall(ny, 2026, 3, 7, 23, 59, 30), ny)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()

        advanceTimeBy(31_000); runCurrent()
        assertEquals(LocalDate.of(2026, 3, 8), seen.last())

        advanceTimeBy(22 * hour + 58 * minute); runCurrent()
        assertEquals(LocalDate.of(2026, 3, 8), seen.last())     // 23:00 elapsed local time is not yet midnight
        advanceTimeBy(2 * minute); runCurrent()
        assertEquals(LocalDate.of(2026, 3, 9), seen.last())
        assertEquals(3, seen.size)
        job.cancel()
    }

    @Test
    fun notices_aTimeZoneChangeWithinAMinute() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 12, 0), utc)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()

        clock.zone = ZoneId.of("Pacific/Auckland")             // 12:00 UTC is 01:00 on Oct 10 there
        advanceTimeBy(minute + 1); runCurrent()

        assertEquals(LocalDate.of(2026, 10, 10), seen.last())
        job.cancel()
    }

    @Test
    fun noticesTheWallClockBeingSetForwardWithinAMinute() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 12, 0), utc)
        val seen = mutableListOf<LocalDate>()
        val job = collect(clock, seen)
        runCurrent()

        clock.jumpMs = 24 * hour
        advanceTimeBy(minute + 1); runCurrent()

        assertEquals(LocalDate.of(2026, 10, 10), seen.last())
        job.cancel()
    }

    @Test
    fun neverWaitsLongerThanTheSleepSafePollingInterval() = runTest {
        val clock = VirtualClock(testScheduler, wall(utc, 2026, 10, 9, 1, 0), utc)
        val source = TimeSourceCurrentDate(clock)
        val wait = source.untilNextCheckMs()
        assertTrue(wait in 1..TimeSourceCurrentDate.MAX_POLL_MS)
        assertEquals(TimeSourceCurrentDate.MAX_POLL_MS, 60_000L)
    }
}
