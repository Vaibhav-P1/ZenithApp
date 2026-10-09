package com.example.zenith.testutil

import com.example.zenith.domain.time.TimeSource
import java.time.ZoneId

/** Wall and monotonic clocks that tests move independently (clock changes, reboots). */
class FakeTimeSource(
    var wall: Long,
    var elapsed: Long = 1_000_000L,
    var boot: Int = 7,
    var zone: ZoneId = ZoneId.of("UTC")
) : TimeSource {
    override fun wallMs() = wall
    override fun elapsedRealtimeMs() = elapsed
    override fun bootCount() = boot
    override fun zoneId() = zone

    /** Time passes normally: both clocks advance. */
    fun advance(ms: Long) { wall += ms; elapsed += ms }
}
