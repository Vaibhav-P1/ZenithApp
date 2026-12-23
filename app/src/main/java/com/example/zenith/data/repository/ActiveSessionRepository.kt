package com.example.zenith.data.repository

import androidx.room.withTransaction
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.ActiveInterval
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.domain.time.PeriodKeys
import com.example.zenith.domain.time.RunInterval
import com.example.zenith.domain.time.SessionSplitter
import com.example.zenith.domain.time.TimeSource
import com.example.zenith.domain.timer.TimerRecovery
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

sealed class FinalizeResult {
    /** There was no active session (already finalized, or never started). */
    data object NothingActive : FinalizeResult()

    /** The session was shorter than the minimum and was discarded. */
    data class TooShort(val totalSeconds: Int) : FinalizeResult()

    data class Saved(val segments: List<StudySession>, val totalSeconds: Int) : FinalizeResult()
}

// Durable owner of the in-progress session. Every mutation is a single Room transaction, so a
// crash leaves either the old state or the new one. Elapsed time uses the monotonic clock;
// wall-clock time is used only to place intervals on local days.
@Singleton
class ActiveSessionRepository @Inject constructor(
    private val db: AppDatabase,
    private val time: TimeSource
) {
    private val dao get() = db.activeSessionDao

    fun observe(): Flow<ActiveSession?> = dao.observe()

    suspend fun current(): ActiveSession? = dao.get()

    /** Starts a session. If one already exists it is returned unchanged (never taken over). */
    suspend fun start(ownerUid: String, category: String): ActiveSession = db.withTransaction {
        dao.get() ?: run {
            val wall = time.wallMs()
            val session = ActiveSession(
                clientSessionId = UUID.randomUUID().toString(),
                ownerUid = ownerUid,
                category = category,
                state = ActiveSession.STATE_RUNNING,
                zoneId = time.zoneId().id,
                startWallMs = wall,
                accumulatedActiveMs = 0L,
                lastResumeElapsedRealtimeMs = time.elapsedRealtimeMs(),
                lastResumeWallMs = wall,
                bootCount = time.bootCount(),
                lastHeartbeatWallMs = wall,
                updatedAt = wall
            )
            dao.upsert(session)
            session
        }
    }

    /** Running -> paused. Returns null if there is nothing running. */
    suspend fun pause(): ActiveSession? = db.withTransaction {
        val s = dao.get()
        if (s == null || s.state != ActiveSession.STATE_RUNNING) return@withTransaction null
        val runMs = runningMs(s)
        if (runMs > 0) {
            dao.insertInterval(ActiveInterval(
                clientSessionId = s.clientSessionId,
                startWallMs = s.lastResumeWallMs,
                endWallMs = s.lastResumeWallMs + runMs
            ))
        }
        val wall = time.wallMs()
        s.copy(
            state = ActiveSession.STATE_PAUSED,
            accumulatedActiveMs = s.accumulatedActiveMs + runMs,
            lastHeartbeatWallMs = wall,
            updatedAt = wall
        ).also { dao.upsert(it) }
    }

    /** Paused -> running. Returns null if there is nothing paused. */
    suspend fun resume(): ActiveSession? = db.withTransaction {
        val s = dao.get()
        if (s == null || s.state != ActiveSession.STATE_PAUSED) return@withTransaction null
        val wall = time.wallMs()
        s.copy(
            state = ActiveSession.STATE_RUNNING,
            lastResumeElapsedRealtimeMs = time.elapsedRealtimeMs(),
            lastResumeWallMs = wall,
            bootCount = time.bootCount(),
            lastHeartbeatWallMs = wall,
            updatedAt = wall
        ).also { dao.upsert(it) }
    }

    /** Records "the app was alive now". Only meaningful for a running session. */
    suspend fun heartbeat() {
        db.withTransaction {
            val s = dao.get() ?: return@withTransaction
            if (s.state != ActiveSession.STATE_RUNNING) return@withTransaction
            val wall = time.wallMs()
            dao.upsert(s.copy(lastHeartbeatWallMs = wall, updatedAt = wall))
        }
    }

    /** Active milliseconds so far. Never negative, even if the monotonic clock was reset. */
    fun elapsedMs(s: ActiveSession): Long =
        s.accumulatedActiveMs + if (s.state == ActiveSession.STATE_RUNNING) runningMs(s) else 0L

    /** Ends the session using the monotonic clock. Safe to call repeatedly and concurrently. */
    suspend fun finalize(interrupted: Boolean = false): FinalizeResult =
        finalizeInternal(interrupted) { runningMs(it) }

    /**
     * Ends an interrupted session (reboot, process death past the grace window) at a known
     * wall-clock time. The monotonic clock cannot be trusted across those events.
     */
    suspend fun finalizeInterruptedAt(endWallMs: Long): FinalizeResult =
        finalizeInternal(interrupted = true) { endWallMs - it.lastResumeWallMs }

    /**
     * If the stored session belongs to a different account than [uid], saves it for its real
     * owner (never for [uid]) and clears it. A running session is saved up to its last
     * heartbeat, capped at the safety limit, and marked interrupted. Returns null when there
     * is nothing foreign to finalize. Emits no events: the new account must not be told about it.
     */
    suspend fun finalizeIfOwnedByOther(uid: String): FinalizeResult? {
        val s = dao.get() ?: return null
        if (s.ownerUid == uid) return null
        if (s.state != ActiveSession.STATE_RUNNING) return finalize(interrupted = true)
        val capEnd = s.lastResumeWallMs + (TimerRecovery.MAX_ACTIVE_MS - s.accumulatedActiveMs)
        val heartbeatEnd = maxOf(s.lastResumeWallMs, s.lastHeartbeatWallMs)
        return finalizeInterruptedAt(minOf(heartbeatEnd, capEnd))
    }

    /** Waits until no session is active. Returns false if [timeoutMs] passes first. */
    suspend fun awaitNoActiveSession(timeoutMs: Long): Boolean =
        withTimeoutOrNull(timeoutMs) {
            dao.observe().first { it == null }
            true
        } ?: false

    /**
     * The active session's seconds that fall on [date] so far, counted exactly as [finalize]
     * would save them now (paused gaps out, 12 h cap, split at local midnight); 0 when nothing
     * is active. Read-only: Focus mode's goal bar polls it while a session runs.
     */
    suspend fun activeSecondsOn(date: LocalDate): Int = db.withTransaction {
        val s = dao.get() ?: return@withTransaction 0
        SessionSplitter.secondsOn(runIntervals(s) { runningMs(it) }, zoneOf(s), date)
    }

    private fun runningMs(s: ActiveSession): Long =
        (time.elapsedRealtimeMs() - s.lastResumeElapsedRealtimeMs).coerceAtLeast(0L)

    private fun zoneOf(s: ActiveSession): ZoneId =
        runCatching { ZoneId.of(s.zoneId) }.getOrElse { time.zoneId() }

    // The closed intervals plus, for a running session, the open one. Call inside a transaction.
    private suspend fun runIntervals(
        s: ActiveSession,
        openIntervalMs: (ActiveSession) -> Long
    ): List<RunInterval> {
        val intervals = dao.getIntervals(s.clientSessionId)
            .map { RunInterval(it.startWallMs, it.endWallMs) }
            .toMutableList()
        if (s.state == ActiveSession.STATE_RUNNING) {
            // The service checks the 12 h cap only every 30 s, so a Stop just after the cap must not
            // save more than the cap (the cloud copy and the product rule both forbid it).
            val closedMs = intervals.sumOf { it.endMs - it.startMs }
            val room = (TimerRecovery.MAX_ACTIVE_MS - closedMs).coerceAtLeast(0L)
            val openMs = openIntervalMs(s).coerceAtLeast(0L).coerceAtMost(room)
            if (openMs > 0) intervals += RunInterval(s.lastResumeWallMs, s.lastResumeWallMs + openMs)
        }
        return intervals
    }

    private suspend fun finalizeInternal(
        interrupted: Boolean,
        openIntervalMs: (ActiveSession) -> Long
    ): FinalizeResult = db.withTransaction {
        val s = dao.get() ?: return@withTransaction FinalizeResult.NothingActive

        val intervals = runIntervals(s, openIntervalMs)
        val zone = zoneOf(s)
        val segments = SessionSplitter.split(intervals, zone)
        val totalSeconds = segments.sumOf { it.seconds }

        dao.deleteIntervals(s.clientSessionId)
        dao.delete()

        if (totalSeconds < MIN_SESSION_SECONDS) {
            return@withTransaction FinalizeResult.TooShort(totalSeconds)
        }

        val rows = segments.map { seg ->
            StudySession(
                category = s.category,
                durationSeconds = seg.seconds,
                startTime = seg.startMs,
                endTime = seg.endMs,
                note = "",
                date = PeriodKeys.daily(seg.date),
                ownerUid = s.ownerUid,
                clientSessionId = s.clientSessionId,
                segmentIndex = seg.index,
                zoneId = s.zoneId,
                interrupted = interrupted
            )
        }
        db.sessionDao.insertSegmentsIgnoringDuplicates(rows)
        db.syncStateDao.insertIfAbsent(SyncState(s.ownerUid, dirty = false, lastSyncedAt = 0L, lastError = null))
        db.syncStateDao.markDirty(s.ownerUid)

        FinalizeResult.Saved(rows, totalSeconds)
    }

    companion object {
        const val MIN_SESSION_SECONDS = 10
    }
}
