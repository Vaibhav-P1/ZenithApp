package com.example.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

// Durable state of the one session that may be in progress. Single row (id = 1).
// Elapsed time = accumulatedActiveMs + (SystemClock.elapsedRealtime() - lastResumeElapsedRealtimeMs)
// while RUNNING. bootCount (Settings.Global.BOOT_COUNT) tells recovery whether the
// monotonic clock was reset by a reboot.
@Entity(tableName = "active_session")
data class ActiveSession(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val clientSessionId: String,
    val ownerUid: String,
    val category: String,
    val state: String,
    val zoneId: String,
    val startWallMs: Long,
    val accumulatedActiveMs: Long,
    val lastResumeElapsedRealtimeMs: Long,
    val lastResumeWallMs: Long,
    val bootCount: Int,
    val lastHeartbeatWallMs: Long,
    val updatedAt: Long
) {
    companion object {
        const val SINGLETON_ID = 1
        const val STATE_RUNNING = "RUNNING"
        const val STATE_PAUSED = "PAUSED"
    }
}
