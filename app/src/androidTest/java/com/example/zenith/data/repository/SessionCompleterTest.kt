package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.domain.timer.InterruptReason
import com.example.zenith.domain.timer.RecoveryDecision
import com.example.zenith.domain.timer.SessionEvent
import com.example.zenith.domain.timer.SessionEvents
import com.example.zenith.testutil.FakeTimeSource
import java.time.ZoneId
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private class RecordingScheduler(var failWith: Throwable? = null) : SyncScheduler {
    var requests = 0
    override fun requestSync() {
        requests++
        failWith?.let { throw it }
    }
}

class SessionCompleterTest {

    private lateinit var db: AppDatabase
    private lateinit var time: FakeTimeSource
    private lateinit var sessions: ActiveSessionRepository
    private lateinit var scheduler: RecordingScheduler
    private lateinit var events: SessionEvents
    private lateinit var completer: SessionCompleter

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        time = FakeTimeSource(wall = 1_800_000_000_000L, zone = ZoneId.of("UTC"))
        sessions = ActiveSessionRepository(db, time)
        scheduler = RecordingScheduler()
        events = SessionEvents()
        completer = SessionCompleter(sessions, scheduler, events)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun collectEvents(block: suspend () -> Unit): List<SessionEvent> {
        val seen = mutableListOf<SessionEvent>()
        kotlinx.coroutines.coroutineScope {
            val job = launch(start = CoroutineStart.UNDISPATCHED) { events.events.collect { seen += it } }
            block()
            kotlinx.coroutines.yield() // let the collector drain what block() emitted
            job.cancel()
        }
        return seen
    }

    @Test
    fun stopSavesSyncsAndReportsSavedSeconds() = runBlocking {
        sessions.start("alice", "DSA")
        time.advance(90_000)

        val seen = collectEvents { completer.stop() }

        val stored = db.sessionDao.getAllSessions("alice").first().single()
        assertEquals(listOf<SessionEvent>(SessionEvent.Saved(90, stored.clientSessionId!!)), seen)
        assertEquals(1, scheduler.requests)
    }

    @Test
    fun stopOnATooShortSessionReportsItAndDoesNotSync() = runBlocking {
        sessions.start("alice", "DSA")
        time.advance(4_000)

        val seen = collectEvents { completer.stop() }

        assertEquals(listOf<SessionEvent>(SessionEvent.TooShort(4)), seen)
        assertEquals(0, scheduler.requests)
    }

    @Test
    fun secondStopIsSilentAndDoesNotSyncAgain() = runBlocking {
        sessions.start("alice", "DSA")
        time.advance(60_000)
        completer.stop()

        val seen = collectEvents { completer.stop() }

        assertTrue(seen.isEmpty())
        assertEquals(1, scheduler.requests)
        assertEquals(1, db.sessionDao.getAllSessions("alice").first().size)
    }

    @Test
    fun aBrokenSchedulerNeverLosesTheSavedSessionOrThrows() = runBlocking {
        scheduler.failWith = IllegalStateException("scheduler broke")
        sessions.start("alice", "DSA")
        time.advance(60_000)

        val seen = collectEvents { completer.stop() }

        val stored = db.sessionDao.getAllSessions("alice").first().single()
        assertEquals(listOf<SessionEvent>(SessionEvent.Saved(60, stored.clientSessionId!!)), seen)
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun interruptedFinalizeSavesUpToTheGivenTimeAndReportsTheReason() = runBlocking {
        sessions.start("alice", "DSA")
        val startWall = sessions.current()!!.startWallMs
        time.advance(3 * 3_600_000L)

        val seen = collectEvents {
            completer.finalizeAt(RecoveryDecision.FinalizeAt(startWall + 40 * 60_000L, InterruptReason.PROCESS_DEATH))
        }

        assertEquals(listOf<SessionEvent>(SessionEvent.Interrupted(2400, InterruptReason.PROCESS_DEATH)), seen)
        val row = db.sessionDao.getAllSessions("alice").first().single()
        assertEquals(2400, row.durationSeconds)
        assertTrue(row.interrupted)
        assertEquals(1, scheduler.requests)
    }

    @Test
    fun interruptedFinalizeWithNothingActiveDoesNothing() = runBlocking {
        val seen = collectEvents {
            completer.finalizeAt(RecoveryDecision.FinalizeAt(time.wall, InterruptReason.REBOOT))
        }
        assertTrue(seen.isEmpty())
        assertEquals(0, scheduler.requests)
    }
}
