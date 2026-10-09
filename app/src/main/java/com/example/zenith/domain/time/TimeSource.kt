package com.example.zenith.domain.time

import java.time.ZoneId

// Everything the timer needs to know about "now". An interface so tests can move wall and
// monotonic time independently (clock changes, reboots).
interface TimeSource {
    /** Wall-clock epoch milliseconds. Can jump if the user changes the clock. */
    fun wallMs(): Long

    /** Monotonic milliseconds since boot, including deep sleep. Resets on reboot. */
    fun elapsedRealtimeMs(): Long

    /** Number of boots so far; a change means elapsedRealtimeMs was reset. */
    fun bootCount(): Int

    /** Zone used to place a session on local days. */
    fun zoneId(): ZoneId
}
