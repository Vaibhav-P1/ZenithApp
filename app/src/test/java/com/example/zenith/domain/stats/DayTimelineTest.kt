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

    // The bar covers the whole day, 00:00 to 24:00.

    @Test fun aSessionIsPlacedByItsStartAndLength() {
        val b = DayTimeline.blocks(listOf(session(6, 0, 72)), zone).single()
        assertEquals(6f / 24f, b.startFraction, 0.0001f)
        assertEquals(1.2f / 24f, b.widthFraction, 0.0001f)
    }

    @Test fun midnightIsZeroAndNoonIsHalf() {
        assertEquals(0f, DayTimeline.fractionAt(at(0, 0), zone), 0.0001f)
        assertEquals(0.5f, DayTimeline.fractionAt(at(12, 0), zone), 0.0001f)
    }

    @Test fun aLateEveningSessionIsShown() {
        // Owner's report: sessions at 22:10-22:13 did not appear on "Your day".
        val b = DayTimeline.blocks(listOf(session(22, 10, 3)), zone).single()
        assertEquals((22f + 10f / 60f) / 24f, b.startFraction, 0.0001f)
        assertEquals((3f / 60f) / 24f, b.widthFraction, 0.0001f)
    }

    @Test fun theNowMarkerIsPlacedLateInTheEvening() {
        // Was clamped to the right edge (and clipped away) after 22:00.
        assertEquals((22f + 20f / 60f) / 24f, DayTimeline.fractionAt(at(22, 20), zone), 0.0001f)
    }

    @Test fun anEarlyMorningSessionIsShown() {
        val b = DayTimeline.blocks(listOf(session(1, 0, 30)), zone).single()
        assertEquals(1f / 24f, b.startFraction, 0.0001f)
    }

    @Test fun aSessionEndingAtMidnightReachesTheRightEdgeAndNoFurther() {
        val b = DayTimeline.blocks(listOf(session(23, 30, 30)), zone).single()
        assertEquals(1f, b.startFraction + b.widthFraction, 0.0001f)
    }

    @Test fun anEmptySessionGetsNoBlock() {
        assertTrue(DayTimeline.blocks(listOf(session(9, 0, 0)), zone).isEmpty())
    }

    @Test fun hourMarksSpanTheWholeDay() {
        assertEquals(listOf(0, 6, 12, 18, 24), DayTimeline.HOUR_MARKS)
        assertEquals(0f, DayTimeline.markFraction(0), 0.0001f)
        assertEquals(1f, DayTimeline.markFraction(24), 0.0001f)
    }

    @Test fun oneBlockPerSessionInTheGivenOrder() {
        val blocks = DayTimeline.blocks(listOf(session(14, 5, 15), session(8, 10, 35)), zone)
        assertEquals(2, blocks.size)
        assertTrue(blocks[0].startFraction > blocks[1].startFraction)
    }
}
