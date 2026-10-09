package com.example.zenith.domain.timer

import com.example.zenith.data.local.entity.ActiveSession

// Snapshot of the clocks at decision time.
data class Clocks(val wallMs: Long, val elapsedRealtimeMs: Long, val bootCount: Int)

enum class Trigger {
    /** The system recreated the service after killing it (null intent). */
    SERVICE_RESTART,

    /** The user opened the app. */
    APP_OPEN
}

enum class InterruptReason { REBOOT, PROCESS_DEATH, CAP }

sealed class RecoveryDecision {
    data object NoActiveSession : RecoveryDecision()

    /** Keep the session going (or keep it paused). */
    data object Resume : RecoveryDecision()

    /** Do not touch the data; stop the service and let the user's next app open decide. */
    data object LeaveForUser : RecoveryDecision()

    /** Save the session up to [endWallMs] and mark it interrupted. */
    data class FinalizeAt(val endWallMs: Long, val reason: InterruptReason) : RecoveryDecision()
}

// Pure policy for what to do with a persisted active session.
//
//  * A reboot resets the monotonic clock, so the session is saved up to the last heartbeat.
//  * The 12 h cap applies to running time and ends the session exactly at the cap.
//  * The 5 minute grace window only governs automatic service restarts. Reopening the app
//    later never discards a session: time up to the last heartbeat is saved.
//  * If the service is alive in this process (serviceAlive), it never died, so deep sleep
//    (which pauses the heartbeat) must not be mistaken for a crash.
object TimerRecovery {

    const val HEARTBEAT_MS = 30_000L
    const val RESTART_GRACE_MS = 5 * 60_000L
    const val MAX_ACTIVE_MS = 12 * 60 * 60_000L

    fun decide(
        session: ActiveSession?,
        clocks: Clocks,
        trigger: Trigger,
        serviceAlive: Boolean
    ): RecoveryDecision {
        if (session == null) return RecoveryDecision.NoActiveSession
        if (session.state != ActiveSession.STATE_RUNNING) return RecoveryDecision.Resume

        val capEndWall = session.lastResumeWallMs + (MAX_ACTIVE_MS - session.accumulatedActiveMs)
        val heartbeatEnd = maxOf(session.lastResumeWallMs, session.lastHeartbeatWallMs)

        if (rebooted(session, clocks)) {
            return RecoveryDecision.FinalizeAt(minOf(heartbeatEnd, capEndWall), InterruptReason.REBOOT)
        }

        val activeMs = session.accumulatedActiveMs +
            (clocks.elapsedRealtimeMs - session.lastResumeElapsedRealtimeMs)
        if (activeMs >= MAX_ACTIVE_MS) {
            return RecoveryDecision.FinalizeAt(capEndWall, InterruptReason.CAP)
        }

        if (serviceAlive) return RecoveryDecision.Resume

        val gapMs = (clocks.wallMs - session.lastHeartbeatWallMs).coerceAtLeast(0L)
        return when {
            gapMs <= RESTART_GRACE_MS -> RecoveryDecision.Resume
            trigger == Trigger.SERVICE_RESTART -> RecoveryDecision.LeaveForUser
            else -> RecoveryDecision.FinalizeAt(
                minOf(heartbeatEnd, capEndWall), InterruptReason.PROCESS_DEATH
            )
        }
    }

    private fun rebooted(session: ActiveSession, clocks: Clocks): Boolean {
        val bootChanged = session.bootCount != -1 && clocks.bootCount != -1 &&
            session.bootCount != clocks.bootCount
        val monotonicReset = clocks.elapsedRealtimeMs < session.lastResumeElapsedRealtimeMs
        return bootChanged || monotonicReset
    }
}
