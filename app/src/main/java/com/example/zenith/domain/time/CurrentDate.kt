package com.example.zenith.domain.time

import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

// The calendar day the user is living in, as a stream. Screens and repositories that depend on
// "today / this week / this month" collect this so they move on at midnight without a restart.
interface CurrentDate {
    /** The current local date; emits again every time the date changes. */
    val today: Flow<LocalDate>

    fun now(): LocalDate
}

// Reads the date from TimeSource in the device's current zone. It re-checks right at the next
// local midnight, and at least every MAX_POLL_MS: coroutine delays do not advance during deep
// sleep, and the user can change the clock or the time zone, so waiting for one long delay
// could leave the date stale. A check is a couple of arithmetic operations.
class TimeSourceCurrentDate @Inject constructor(
    private val time: TimeSource
) : CurrentDate {

    override fun now(): LocalDate =
        Instant.ofEpochMilli(time.wallMs()).atZone(time.zoneId()).toLocalDate()

    override val today: Flow<LocalDate> = flow {
        while (true) {
            emit(now())
            delay(untilNextCheckMs())
        }
    }.distinctUntilChanged()

    internal fun untilNextCheckMs(): Long {
        val zone = time.zoneId()
        val nowMs = time.wallMs()
        val date = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val nextMidnightMs = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return (nextMidnightMs - nowMs + 1).coerceIn(1L, MAX_POLL_MS)
    }

    companion object {
        const val MAX_POLL_MS = 60_000L
    }
}
