package com.example.zenith.domain.history

import com.example.zenith.data.local.entity.StudySession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryGroupingTest {

    private fun row(
        id: Int, date: String, start: Long, seconds: Int, category: String = "DSA",
        client: String? = null, segment: Int = 0, note: String = ""
    ) = StudySession(
        id = id, category = category, durationSeconds = seconds, startTime = start,
        endTime = start + seconds * 1000L, note = note, date = date,
        ownerUid = "u", clientSessionId = client, segmentIndex = segment
    )

    @Test
    fun emptyInputGivesNoDays() {
        assertTrue(HistoryGrouping.group(emptyList()).isEmpty())
    }

    @Test
    fun groupsByDayNewestDayFirstAndNewestSessionFirst() {
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-01", 1_000, 60, client = "a"),
                row(2, "2026-10-02", 5_000, 120, client = "b"),
                row(3, "2026-10-02", 9_000, 30, client = "c")
            )
        )
        assertEquals(listOf("2026-10-02", "2026-10-01"), days.map { it.date })
        assertEquals(listOf("c", "b"), days[0].sessions.map { it.key })
        assertEquals(150, days[0].totalSeconds)
        assertEquals(60, days[1].totalSeconds)
    }

    @Test
    fun segmentsOfOneSessionBecomeOneEntryOnTheDayItStarted() {
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-01", 1_000, 600, client = "split", segment = 0, note = "late night"),
                row(2, "2026-10-02", 700_000, 300, client = "split", segment = 1, note = "late night")
            )
        )
        assertEquals(1, days.size)
        assertEquals("2026-10-01", days.single().date)
        val s = days.single().sessions.single()
        assertEquals(900, s.totalSeconds)
        assertEquals(2, s.segments.size)
        assertEquals(1_000L, s.startTime)
        assertEquals(700_000L + 300_000L, s.endTime)
        assertEquals("late night", s.note)
    }

    @Test
    fun segmentOrderInTheInputDoesNotMatter() {
        val days = HistoryGrouping.group(
            listOf(
                row(2, "2026-10-02", 700_000, 300, client = "split", segment = 1),
                row(1, "2026-10-01", 1_000, 600, client = "split", segment = 0)
            )
        )
        assertEquals("2026-10-01", days.single().date)
        assertEquals(listOf(0, 1), days.single().sessions.single().segments.map { it.segmentIndex })
    }

    @Test
    fun rowsWithoutAClientSessionIdStaySeparate() {
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-01", 1_000, 60),
                row(2, "2026-10-01", 2_000, 60)
            )
        )
        assertEquals(2, days.single().sessions.size)
    }

    @Test
    fun aDaysTotalOnlyCountsTheSegmentsOfThatDayThroughTheirSessionEntries() {
        // The entry total is the whole logical session (900 s) because History lists sessions,
        // not per-day minutes; the per-day statistics screens use the segment rows directly.
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-01", 1_000, 600, client = "split", segment = 0),
                row(2, "2026-10-02", 700_000, 300, client = "split", segment = 1)
            )
        )
        assertEquals(900, days.single().totalSeconds)
    }

    @Test
    fun filterByNullCategoryKeepsEverything() {
        val days = HistoryGrouping.group(listOf(row(1, "2026-10-01", 1_000, 60, client = "a")))
        assertEquals(days, HistoryGrouping.filterByCategory(days, null))
    }

    @Test
    fun filterKeepsOnlyThatSubjectAndRecomputesDayTotals() {
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-02", 1_000, 600, category = "DSA", client = "a"),
                row(2, "2026-10-02", 9_000, 300, category = "OS", client = "b"),
                row(3, "2026-10-01", 5_000, 120, category = "OS", client = "c")
            )
        )
        val os = HistoryGrouping.filterByCategory(days, "OS")
        assertEquals(listOf("2026-10-02", "2026-10-01"), os.map { it.date })
        assertEquals(300, os[0].totalSeconds)
        assertEquals(listOf("b"), os[0].sessions.map { it.key })
    }

    @Test
    fun filterDropsDaysWithNoMatchingSession() {
        val days = HistoryGrouping.group(
            listOf(
                row(1, "2026-10-02", 1_000, 600, category = "DSA", client = "a"),
                row(2, "2026-10-01", 5_000, 120, category = "OS", client = "c")
            )
        )
        assertEquals(listOf("2026-10-02"), HistoryGrouping.filterByCategory(days, "DSA").map { it.date })
        assertTrue(HistoryGrouping.filterByCategory(days, "Dev").isEmpty())
    }
}
