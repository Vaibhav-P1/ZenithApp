package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DayTimelineTest {

    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 10, 19)

    private fun at(hour: Int, minute: Int) = day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun session(hour: Int, minute: Int, minutes: Int) = StudySession(
        category = "DSA", durationSeconds = minutes * 60,
        startTime = at(hour, minute), endTime = at(hour, minute) + minutes * 60_000L, date = day.toString()
    )

    // The window is 06:00 to 22:00, 16 hours.

    @Test fun aSessionIsPlacedByItsStartAndLength() {
        val b = DayTimeline.blocks(listOf(session(8, 0, 48)), zone).single()
        assertEquals(2f / 16f, b.startFraction, 0.0001f)
        assertEquals(0.8f / 16f, b.widthFraction, 0.0001f)
    }

    @Test fun startOfWindowIsZeroAndEndIsOne() {
        assertEquals(0f, DayTimeline.fractionAt(at(6, 0), zone), 0.0001f)
        assertEquals(1f, DayTimeline.fractionAt(at(22, 0), zone), 0.0001f)
    }

    @Test fun timesOutsideTheWindowAreClamped() {
        assertEquals(0f, DayTimeline.fractionAt(at(5, 0), zone), 0.0001f)
        assertEquals(1f, DayTimeline.fractionAt(at(23, 30), zone), 0.0001f)
    }

    @Test fun anEarlySessionIsClampedToTheLeftEdgeAndKeepsOnlyItsVisiblePart() {
        // 05:00 to 07:00: only 06:00-07:00 is inside the window
        val b = DayTimeline.blocks(listOf(session(5, 0, 120)), zone).single()
        assertEquals(0f, b.startFraction, 0.0001f)
        assertEquals(1f / 16f, b.widthFraction, 0.0001f)
    }

    @Test fun aLateSessionNeverRunsPastTheRightEdge() {
        // 21:30 to 23:00: only 21:30-22:00 is inside
        val b = DayTimeline.blocks(listOf(session(21, 30, 90)), zone).single()
        assertEquals(15.5f / 16f, b.startFraction, 0.0001f)
        assertEquals(0.5f / 16f, b.widthFraction, 0.0001f)
    }

    @Test fun aSessionEntirelyOutsideTheWindowGetsNoBlock() {
        assertTrue(DayTimeline.blocks(listOf(session(23, 0, 30), session(1, 0, 30)), zone).isEmpty())
    }

    @Test fun oneBlockPerSessionInTheGivenOrder() {
        val blocks = DayTimeline.blocks(listOf(session(14, 5, 15), session(8, 10, 35)), zone)
        assertEquals(2, blocks.size)
        assertTrue(blocks[0].startFraction > blocks[1].startFraction)
    }
}
