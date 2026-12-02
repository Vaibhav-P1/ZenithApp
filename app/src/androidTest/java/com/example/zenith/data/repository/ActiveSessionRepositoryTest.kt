package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.testutil.FakeTimeSource
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ActiveSessionRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var time: FakeTimeSource
    private lateinit var repo: ActiveSessionRepository

    private fun wallOf(zone: ZoneId, y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi), zone).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        time = FakeTimeSource(wall = wallOf(ZoneId.of("UTC"), 2026, 10, 9, 12, 0))
        repo = ActiveSessionRepository(db, time)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun allSessions(): List<StudySession> = db.sessionDao.getAllSessions("alice").first()

    @Test
    fun startCreatesRunningSessionAndIsIdempotent() = runBlocking {
        val first = repo.start("alice", "DSA")
        val second = repo.start("alice", "DSA")

        assertEquals(ActiveSession.STATE_RUNNING, first.state)
        assertEquals("alice", first.ownerUid)
        assertEquals("UTC", first.zoneId)
        assertEquals(7, first.bootCount)
        assertEquals(first.clientSessionId, second.clientSessionId)
    }

    @Test
    fun startNeverTakesOverAnotherAccountsActiveSession() = runBlocking {
        val aliceSession = repo.start("alice", "DSA")
        val attempt = repo.start("bob", "OS")

        assertEquals("alice", attempt.ownerUid)
        assertEquals(aliceSession.clientSessionId, attempt.clientSessionId)
    }

    @Test
    fun finalizeSavesOneSegmentWithMonotonicElapsedTime() = runBlocking {
        val active = repo.start("alice", "DSA")
        time.advance(90_000)

        val result = repo.finalize()

        assertTrue(result is FinalizeResult.Saved)
        val rows = allSessions()
        assertEquals(1, rows.size)
        val row = rows.single()
        assertEquals(90, row.durationSeconds)
        assertEquals("alice", row.ownerUid)
        assertEquals("DSA", row.category)
        assertEquals(active.clientSessionId, row.clientSessionId)
        assertEquals(0, row.segmentIndex)
        assertEquals("UTC", row.zoneId)
        assertEquals("2026-10-09", row.date)
        assertFalse(row.interrupted)
        assertNull(repo.current())
        assertTrue(db.activeSessionDao.getIntervals(active.clientSessionId).isEmpty())
    }

    // Review finding: the 30 s heartbeat enforces the 12 h cap, so a Stop in the last seconds could
    // save a few seconds over it, which the cloud rules (and the product rule) do not allow.
    @Test
    fun stopRightAfterTheTwelveHourCapSavesExactlyTwelveHours() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(12 * 3_600_000L + 25_000L)

        repo.finalize()

        assertEquals(43_200, allSessions().single().durationSeconds)
    }

    @Test
    fun theCapCountsPausedGapsOutAndClosedIntervalsIn() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(11 * 3_600_000L)
        repo.pause()
        time.advance(5 * 3_600_000L)                 // paused time does not count
        repo.resume()
        time.advance(80 * 60_000L)                   // 11 h + 1 h 20 min = over the cap

        repo.finalize()

        assertEquals(43_200, allSessions().sumOf { it.durationSeconds })
    }

    @Test
    fun aNormalSessionIsNotAffectedByTheCap() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(3_600_000L)
        repo.finalize()
        assertEquals(3_600, allSessions().single().durationSeconds)
    }

    @Test
    fun pausedTimeIsNotCounted() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(60_000)
        repo.pause()
        time.advance(600_000)
        repo.resume()
        time.advance(30_000)

        repo.finalize()

        assertEquals(90, allSessions().single().durationSeconds)
    }

    @Test
    fun pauseAndResumeAreNoOpsInTheWrongState() = runBlocking {
        repo.start("alice", "DSA")
        assertNull(repo.resume())            // already running
        time.advance(10_000)
        assertNotNull(repo.pause())
        assertNull(repo.pause())             // already paused
        time.advance(10_000)
        repo.finalize()

        assertEquals(10, allSessions().single().durationSeconds)
    }

    @Test
    fun finalizeWhilePausedUsesAccumulatedTime() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(45_000)
        repo.pause()
        time.advance(3_600_000)

        repo.finalize()

        assertEquals(45, allSessions().single().durationSeconds)
    }

    @Test
    fun sessionAcrossLocalMidnightIsSplitIntoTwoSegments() = runBlocking {
        val kolkata = ZoneId.of("Asia/Kolkata")
        time.zone = kolkata
        time.wall = wallOf(kolkata, 2026, 10, 9, 23, 50)
        val active = repo.start("alice", "DSA")
        time.advance(20 * 60_000)

        val result = repo.finalize() as FinalizeResult.Saved

        val rows = allSessions().sortedBy { it.segmentIndex }
        assertEquals(listOf("2026-10-09", "2026-10-10"), rows.map { it.date })
        assertEquals(listOf(600, 600), rows.map { it.durationSeconds })
        assertEquals(listOf(0, 1), rows.map { it.segmentIndex })
        assertTrue(rows.all { it.clientSessionId == active.clientSessionId && it.zoneId == "Asia/Kolkata" })
        assertEquals(1200, result.totalSeconds)
    }

    @Test
    fun finalizingTwiceCreatesNoDuplicates() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(120_000)

        val first = repo.finalize()
        val second = repo.finalize()

        assertTrue(first is FinalizeResult.Saved)
        assertTrue(second is FinalizeResult.NothingActive)
        assertEquals(1, allSessions().size)
    }

    @Test
    fun concurrentFinalizeSavesExactlyOnce() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(300_000)

        val results = (1..8).map { async(Dispatchers.IO) { repo.finalize() } }.awaitAll()

        assertEquals(1, results.count { it is FinalizeResult.Saved })
        assertEquals(7, results.count { it is FinalizeResult.NothingActive })
        assertEquals(1, allSessions().size)
        assertEquals(300, allSessions().single().durationSeconds)
    }

    @Test
    fun segmentAlreadyOnDiskIsNotDuplicatedByReplayedFinalize() = runBlocking {
        val active = repo.start("alice", "DSA")
        time.advance(100_000)
        // Simulate a previous finalize whose rows were written but whose cleanup was lost.
        db.sessionDao.insertSession(
            StudySession(
                category = "DSA", durationSeconds = 100, startTime = 1, endTime = 2, date = "2026-10-09",
                ownerUid = "alice", clientSessionId = active.clientSessionId, segmentIndex = 0, zoneId = "UTC"
            )
        )

        repo.finalize()

        assertEquals(1, allSessions().count { it.clientSessionId == active.clientSessionId })
        assertNull(repo.current())
    }

    @Test
    fun sessionsShorterThanTenSecondsAreDiscarded() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(9_000)

        val result = repo.finalize()

        assertTrue(result is FinalizeResult.TooShort)
        assertEquals(0, allSessions().size)
        assertNull(repo.current())
        assertNull(db.syncStateDao.get("alice"))
    }

    @Test
    fun savedSessionMarksTheOwnerForSync() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(60_000)

        repo.finalize()

        val state = db.syncStateDao.get("alice")
        assertNotNull(state)
        assertTrue(state!!.dirty)
        assertNull(db.syncStateDao.get("bob"))
    }

    @Test
    fun wallClockJumpDoesNotChangeDuration() = runBlocking {
        val start = time.wall
        repo.start("alice", "DSA")
        time.elapsed += 60_000
        time.wall -= 86_400_000L            // user sets the clock back a day mid-session

        repo.finalize()

        val row = allSessions().single()
        assertEquals(60, row.durationSeconds)
        assertEquals("2026-10-09", row.date)
        assertEquals(start, row.startTime)
        assertEquals(start + 60_000, row.endTime)
    }

    @Test
    fun interruptedFinalizeUsesWallClockUpToTheGivenEnd() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(120_000)
        repo.heartbeat()
        val heartbeatWall = repo.current()!!.lastHeartbeatWallMs
        // Reboot: elapsedRealtime restarts from a small number, boot count changes.
        time.elapsed = 5_000
        time.boot = 8
        time.wall += 3_600_000

        val result = repo.finalizeInterruptedAt(heartbeatWall)

        assertTrue(result is FinalizeResult.Saved)
        val row = allSessions().single()
        assertEquals(120, row.durationSeconds)
        assertTrue(row.interrupted)
    }

    @Test
    fun interruptedFinalizeNeverProducesNegativeTime() = runBlocking {
        repo.start("alice", "DSA")
        val beforeStart = time.wall - 1_000

        val result = repo.finalizeInterruptedAt(beforeStart)

        assertTrue(result is FinalizeResult.TooShort)
        assertEquals(0, allSessions().size)
    }

    @Test
    fun elapsedMsFollowsTheMonotonicClockWhileRunningAndFreezesWhenPaused() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(25_000)
        assertEquals(25_000L, repo.elapsedMs(repo.current()!!))

        repo.pause()
        time.advance(500_000)
        assertEquals(25_000L, repo.elapsedMs(repo.current()!!))

        repo.resume()
        time.advance(5_000)
        assertEquals(30_000L, repo.elapsedMs(repo.current()!!))

        // A clock reset (reboot) must never yield negative elapsed time.
        time.elapsed = 10
        assertTrue(repo.elapsedMs(repo.current()!!) >= 25_000L)
    }

    @Test
    fun foreignRunningSessionIsSavedForItsOwnerUpToTheLastHeartbeat() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(120_000)
        repo.heartbeat()
        time.advance(3_600_000)                    // an hour passes with no heartbeat

        val result = repo.finalizeIfOwnedByOther("bob")

        assertTrue(result is FinalizeResult.Saved)
        val row = db.sessionDao.getAllSessions("alice").first().single()
        assertEquals(120, row.durationSeconds)
        assertTrue(row.interrupted)
        assertEquals(0, db.sessionDao.getAllSessions("bob").first().size)
        assertNull(repo.current())
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
        assertNull(db.syncStateDao.get("bob"))
    }

    @Test
    fun foreignPausedSessionKeepsItsAccumulatedTime() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(45_000)
        repo.pause()

        repo.finalizeIfOwnedByOther("bob")

        assertEquals(45, db.sessionDao.getAllSessions("alice").first().single().durationSeconds)
        assertNull(repo.current())
    }

    @Test
    fun ownSessionOrNoSessionIsNeverTouchedByTheForeignCheck() = runBlocking {
        assertNull(repo.finalizeIfOwnedByOther("alice"))     // nothing active
        repo.start("alice", "DSA")
        time.advance(60_000)

        assertNull(repo.finalizeIfOwnedByOther("alice"))     // same owner

        assertNotNull(repo.current())
        assertEquals(0, db.sessionDao.getAllSessions("alice").first().size)
    }

    @Test
    fun awaitNoActiveSessionReturnsOnceTheSessionIsGone() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(60_000)
        val waiter = async(Dispatchers.IO) { repo.awaitNoActiveSession(timeoutMs = 5_000) }
        repo.finalize()

        assertTrue(waiter.await())
    }

    @Test
    fun awaitNoActiveSessionReturnsImmediatelyWhenIdleAndFalseOnTimeout() = runBlocking {
        assertTrue(repo.awaitNoActiveSession(timeoutMs = 100))
        repo.start("alice", "DSA")
        assertFalse(repo.awaitNoActiveSession(timeoutMs = 200))
    }

    @Test
    fun heartbeatOnlyTouchesRunningSessions() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(30_000)
        repo.pause()
        val before = repo.current()!!
        time.advance(30_000)

        repo.heartbeat()

        assertEquals(before.lastHeartbeatWallMs, repo.current()!!.lastHeartbeatWallMs)
    }
}
