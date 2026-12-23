package com.example.zenith.domain.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// A stretch of actual running time, in wall-clock epoch milliseconds.
data class RunInterval(val startMs: Long, val endMs: Long)

// The part of a session that falls on one local calendar day.
data class DaySegment(
    val date: LocalDate,
    val index: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
    val seconds: Int
)

// Splits run intervals at local midnights in an explicit zone. Day boundaries come from
// atStartOfDay(zone), so 23 h / 25 h DST days and 30-minute shifts are handled by java.time.
//
// Whole seconds use cumulative rounding: the seconds of segment i are
// round(cumulativeMs_i / 1000) - round(cumulativeMs_(i-1) / 1000), so
// sum(seconds) == round(totalMs / 1000) exactly. Segments with 0 seconds are dropped.
object SessionSplitter {

    private class Bucket(var startMs: Long, var endMs: Long, var durationMs: Long)

    fun split(intervals: List<RunInterval>, zone: ZoneId): List<DaySegment> {
        val buckets = sortedMapOf<LocalDate, Bucket>()

        for (interval in intervals) {
            var cursor = interval.startMs
            while (cursor < interval.endMs) {
                val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
                val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                val pieceEnd = minOf(interval.endMs, nextMidnight)
                val bucket = buckets.getOrPut(date) { Bucket(cursor, pieceEnd, 0L) }
                bucket.startMs = minOf(bucket.startMs, cursor)
                bucket.endMs = maxOf(bucket.endMs, pieceEnd)
                bucket.durationMs += pieceEnd - cursor
                cursor = pieceEnd
            }
        }

        var cumulativeMs = 0L
        var previousRounded = 0L
        val result = ArrayList<DaySegment>()
        for ((date, bucket) in buckets) {
            cumulativeMs += bucket.durationMs
            val rounded = (cumulativeMs + 500) / 1000
            val seconds = (rounded - previousRounded).toInt()
            previousRounded = rounded
            if (seconds > 0) {
                result += DaySegment(
                    date = date,
                    index = result.size,
                    startMs = bucket.startMs,
                    endMs = bucket.endMs,
                    durationMs = bucket.durationMs,
                    seconds = seconds
                )
            }
        }
        return result
    }

    /** The whole seconds of [intervals] that fall on [date], exactly as [split] would save them. */
    fun secondsOn(intervals: List<RunInterval>, zone: ZoneId, date: LocalDate): Int =
        split(intervals, zone).firstOrNull { it.date == date }?.seconds ?: 0
}
