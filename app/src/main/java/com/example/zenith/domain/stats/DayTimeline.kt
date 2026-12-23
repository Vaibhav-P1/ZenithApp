package com.example.zenith.domain.stats

import com.example.zenith.data.local.entity.StudySession
import java.time.Instant
import java.time.ZoneId

/** A session as a slice of the day bar: both values are fractions (0..1) of the bar's width. */
data class TimelineBlock(val startFraction: Float, val widthFraction: Float)

/**
 * The "Your day" bar covers the whole local day, 00:00 to 24:00. (It used to cover only
 * 06:00-22:00, so late-evening and early-morning sessions and the "now" marker disappeared.)
 */
object DayTimeline {
    const val FROM_HOUR = 0
    const val TO_HOUR = 24
    private const val SPAN_SECONDS = (TO_HOUR - FROM_HOUR) * 3600f

    /** Hours labelled under the bar. */
    val HOUR_MARKS = listOf(0, 6, 12, 18, 24)

    /** Where the label for [hour] goes on the bar (0..1). */
    fun markFraction(hour: Int): Float = (hour - FROM_HOUR) / (TO_HOUR - FROM_HOUR).toFloat()

    /** Where [epochMs] falls on the bar, clamped to the ends. */
    fun fractionAt(epochMs: Long, zone: ZoneId): Float {
        val local = Instant.ofEpochMilli(epochMs).atZone(zone)
        val secondsIntoWindow = local.toLocalTime().toSecondOfDay() - FROM_HOUR * 3600
        return (secondsIntoWindow / SPAN_SECONDS).coerceIn(0f, 1f)
    }

    /** One block per session, in the given order; anything past midnight is cut off. */
    fun blocks(sessions: List<StudySession>, zone: ZoneId): List<TimelineBlock> =
        sessions.mapNotNull { s ->
            val start = Instant.ofEpochMilli(s.startTime).atZone(zone).toLocalTime().toSecondOfDay()
            val from = (start - FROM_HOUR * 3600).coerceAtLeast(0)
            val to = (start + s.durationSeconds - FROM_HOUR * 3600).coerceAtMost((TO_HOUR - FROM_HOUR) * 3600)
            if (to <= from) null else TimelineBlock(from / SPAN_SECONDS, (to - from) / SPAN_SECONDS)
        }
}
