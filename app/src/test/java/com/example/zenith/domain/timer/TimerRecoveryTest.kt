package com.example.zenith.domain.timer

import com.example.zenith.data.local.entity.ActiveSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerRecoveryTest {

    private val minute = 60_000L
    private val hour = 60 * minute

    private val t0 = 1_800_000_000_000L   // arbitrary wall-clock origin

    private fun session(
        state: String = ActiveSession.STATE_RUNNING,
        accumulated: Long = 0L,
        resumeWall: Long = t0,
        resumeElapsed: Long = 1_000_000L,
        heartbeatWall: Long = t0,
        boot: Int = 7
    ) = ActiveSession(
        clientSessionId = "c", ownerUid = "u", category = "DSA", state = state, zoneId = "UTC",
        startWallMs = t0, accumulatedActiveMs = accumulated,
        lastResumeElapsedRealtimeMs = resumeElapsed, lastResumeWallMs = resumeWall,
        bootCount = boot, lastHeartbeatWallMs = heartbeatWall, updatedAt = heartbeatWall
    )

    /** Clocks `afterMs` after the session's last resume, on the same boot. */
    private fun clocksAfter(afterMs: Long, s: ActiveSession = session(), boot: Int = s.bootCount) = Clocks(
        wallMs = s.lastResumeWallMs + afterMs,
        elapsedRealtimeMs = s.lastResumeElapsedRealtimeMs + afterMs,
        bootCount = boot
    )

    @Test
    fun noSessionMeansNothingToRecover() {
        val d = TimerRecovery.decide(null, Clocks(t0, 1, 7), Trigger.APP_OPEN, serviceAlive = false)
        assertEquals(RecoveryDecision.NoActiveSession, d)
    }

    @Test
    fun pausedSessionIsKeptWhateverTheTriggerOrAge() {
        val s = session(state = ActiveSession.STATE_PAUSED, accumulated = 20 * minute)
        listOf(Trigger.APP_OPEN, Trigger.SERVICE_RESTART).forEach { trigger ->
            val d = TimerRecovery.decide(s, clocksAfter(30 * hour, s), trigger, serviceAlive = false)
            assertEquals(RecoveryDecision.Resume, d)
        }
    }

    @Test
    fun pausedSessionSurvivesAReboot() {
        val s = session(state = ActiveSession.STATE_PAUSED, accumulated = 20 * minute)
        val d = TimerRecovery.decide(s, Clocks(s.lastResumeWallMs + hour, 500, bootCount = 8), Trigger.APP_OPEN, false)
        assertEquals(RecoveryDecision.Resume, d)
    }

    @Test
    fun serviceRestartWithinGraceResumesAndCountsTheGap() {
        val s = session(heartbeatWall = t0 + 10 * minute)
        val clocks = clocksAfter(12 * minute, s)
        assertEquals(RecoveryDecision.Resume, TimerRecovery.decide(s, clocks, Trigger.SERVICE_RESTART, false))
    }

    @Test
    fun graceWindowIsInclusiveAtFiveMinutes() {
        val s = session(heartbeatWall = t0)
        val atLimit = clocksAfter(TimerRecovery.RESTART_GRACE_MS, s)
        val pastLimit = clocksAfter(TimerRecovery.RESTART_GRACE_MS + 1, s)
        assertEquals(RecoveryDecision.Resume, TimerRecovery.decide(s, atLimit, Trigger.SERVICE_RESTART, false))
        assertEquals(RecoveryDecision.LeaveForUser, TimerRecovery.decide(s, pastLimit, Trigger.SERVICE_RESTART, false))
    }

    @Test
    fun automaticRestartAfterGraceLeavesTheSessionUntouchedForTheUser() {
        val s = session(heartbeatWall = t0)
        val d = TimerRecovery.decide(s, clocksAfter(2 * hour, s), Trigger.SERVICE_RESTART, false)
        assertEquals(RecoveryDecision.LeaveForUser, d)
    }

    @Test
    fun reopeningTheAppHoursLaterSavesTimeUpToTheLastHeartbeatInsteadOfDiscarding() {
        val s = session(heartbeatWall = t0 + 40 * minute)
        val d = TimerRecovery.decide(s, clocksAfter(3 * hour, s), Trigger.APP_OPEN, serviceAlive = false)
        assertEquals(RecoveryDecision.FinalizeAt(t0 + 40 * minute, InterruptReason.PROCESS_DEATH), d)
    }

    @Test
    fun reopeningWithFreshHeartbeatResumes() {
        val s = session(heartbeatWall = t0 + 59 * minute)
        val d = TimerRecovery.decide(s, clocksAfter(60 * minute, s), Trigger.APP_OPEN, serviceAlive = false)
        assertEquals(RecoveryDecision.Resume, d)
    }

    @Test
    fun aliveServiceIsTrustedEvenIfDeepSleepStoppedTheHeartbeat() {
        val s = session(heartbeatWall = t0)
        val d = TimerRecovery.decide(s, clocksAfter(5 * hour, s), Trigger.APP_OPEN, serviceAlive = true)
        assertEquals(RecoveryDecision.Resume, d)
    }

    @Test
    fun rebootDetectedByBootCountFinalizesAtLastHeartbeat() {
        val s = session(heartbeatWall = t0 + 25 * minute)
        val clocks = Clocks(wallMs = t0 + 3 * hour, elapsedRealtimeMs = 90_000, bootCount = 8)
        listOf(Trigger.APP_OPEN, Trigger.SERVICE_RESTART).forEach { trigger ->
            assertEquals(
                RecoveryDecision.FinalizeAt(t0 + 25 * minute, InterruptReason.REBOOT),
                TimerRecovery.decide(s, clocks, trigger, serviceAlive = false)
            )
        }
    }

    @Test
    fun rebootDetectedByMonotonicClockResetWhenBootCountIsUnavailable() {
        val s = session(heartbeatWall = t0 + 10 * minute, boot = -1)
        val clocks = Clocks(wallMs = t0 + hour, elapsedRealtimeMs = s.lastResumeElapsedRealtimeMs - 1, bootCount = -1)
        val d = TimerRecovery.decide(s, clocks, Trigger.APP_OPEN, false)
        assertEquals(RecoveryDecision.FinalizeAt(t0 + 10 * minute, InterruptReason.REBOOT), d)
    }

    @Test
    fun rebootEndIsNeverBeforeTheLastResume() {
        // The wall clock was set back, so the heartbeat is earlier than the resume time.
        val s = session(resumeWall = t0, heartbeatWall = t0 - 5 * minute)
        val clocks = Clocks(wallMs = t0 + hour, elapsedRealtimeMs = 10, bootCount = 8)
        val d = TimerRecovery.decide(s, clocks, Trigger.APP_OPEN, false) as RecoveryDecision.FinalizeAt
        assertEquals(t0, d.endWallMs)
    }

    @Test
    fun capReachedFinalizesExactlyAtTwelveHours() {
        val s = session(heartbeatWall = t0 + 11 * hour)
        val d = TimerRecovery.decide(s, clocksAfter(13 * hour, s), Trigger.APP_OPEN, serviceAlive = true)
        assertEquals(RecoveryDecision.FinalizeAt(t0 + 12 * hour, InterruptReason.CAP), d)
    }

    @Test
    fun capAccountsForTimeAccumulatedBeforeTheLastResume() {
        val s = session(accumulated = 11 * hour, resumeWall = t0, heartbeatWall = t0 + 30 * minute)
        val d = TimerRecovery.decide(s, clocksAfter(2 * hour, s), Trigger.SERVICE_RESTART, serviceAlive = false)
        assertEquals(RecoveryDecision.FinalizeAt(t0 + hour, InterruptReason.CAP), d)
    }

    @Test
    fun justUnderTheCapIsNotFinalized() {
        val s = session(heartbeatWall = t0 + 12 * hour - minute)
        val d = TimerRecovery.decide(s, clocksAfter(12 * hour - 1, s), Trigger.SERVICE_RESTART, serviceAlive = false)
        assertEquals(RecoveryDecision.Resume, d)
    }

    @Test
    fun rebootEndNeverExceedsTheCap() {
        // Heartbeat claims 14 h of running, but the cap ends the session at 12 h.
        val s = session(heartbeatWall = t0 + 14 * hour)
        val clocks = Clocks(wallMs = t0 + 20 * hour, elapsedRealtimeMs = 5, bootCount = 8)
        val d = TimerRecovery.decide(s, clocks, Trigger.APP_OPEN, false) as RecoveryDecision.FinalizeAt
        assertEquals(t0 + 12 * hour, d.endWallMs)
        assertTrue(d.reason == InterruptReason.REBOOT || d.reason == InterruptReason.CAP)
    }

    @Test
    fun wallClockSetBackIsTreatedAsFreshNotStale() {
        val s = session(heartbeatWall = t0 + hour)
        val clocks = Clocks(wallMs = t0, elapsedRealtimeMs = s.lastResumeElapsedRealtimeMs + 20 * minute, bootCount = 7)
        assertEquals(RecoveryDecision.Resume, TimerRecovery.decide(s, clocks, Trigger.SERVICE_RESTART, false))
    }
}
