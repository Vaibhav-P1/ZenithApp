package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.testutil.FakeTimeSource
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// Focus mode's goal bar moves while a session runs: activeSecondsOn gives the running session's
// part of a day, counted the same way finalize will save it (pauses out, 12 h cap, midnight split).
class ActiveSessionLiveSecondsTest {

    private val kolkata = ZoneId.of("Asia/Kolkata")
    private lateinit var db: AppDatabase
    private lateinit var time: FakeTimeSource
    private lateinit var repo: ActiveSessionRepository

    private fun wallOf(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        ZonedDateTime.of(LocalDateTime.of(y, mo, d, h, mi), kolkata).toInstant().toEpochMilli()

    private val oct9: LocalDate = LocalDate.of(2026, 10, 9)
    private val oct10: LocalDate = LocalDate.of(2026, 10, 10)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        time = FakeTimeSource(wall = wallOf(2026, 10, 9, 12, 0), zone = kolkata)
        repo = ActiveSessionRepository(db, time)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun nothingActiveIsZero() = runBlocking {
        assertEquals(0, repo.activeSecondsOn(oct9))
    }

    @Test
    fun aRunningSessionCountsUpWithTheMonotonicClock() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(90_000)
        assertEquals(90, repo.activeSecondsOn(oct9))

        time.advance(60_000)
        assertEquals(150, repo.activeSecondsOn(oct9))
    }

    @Test
    fun pausedTimeIsNotCountedAndAPausedSessionHoldsStill() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(60_000)
        repo.pause()
        time.advance(600_000)
        assertEquals(60, repo.activeSecondsOn(oct9))

        repo.resume()
        time.advance(30_000)
        assertEquals(90, repo.activeSecondsOn(oct9))
    }

    @Test
    fun onlyThePartAfterMidnightCountsForTheNewDay() = runBlocking {
        time.wall = wallOf(2026, 10, 9, 23, 50)
        repo.start("alice", "DSA")
        time.advance(20 * 60_000)

        assertEquals(600, repo.activeSecondsOn(oct10))
        assertEquals(600, repo.activeSecondsOn(oct9))
    }

    @Test
    fun itNeverShowsMoreThanTheTwelveHourCap() = runBlocking {
        repo.start("alice", "DSA")
        time.advance(12 * 3_600_000L + 25_000L)
        assertEquals(43_200, repo.activeSecondsOn(oct9) + repo.activeSecondsOn(oct10))
    }

    @Test
    fun itMatchesWhatStopSaves() = runBlocking {
        time.wall = wallOf(2026, 10, 9, 23, 40)
        repo.start("alice", "DSA")
        time.advance(7 * 60_000 + 400)
        repo.pause()
        time.advance(5 * 60_000)
        repo.resume()
        time.advance(31 * 60_000 + 700)

        val live = mapOf(oct9 to repo.activeSecondsOn(oct9), oct10 to repo.activeSecondsOn(oct10))
        repo.finalize()
        val saved = db.sessionDao.getAllSessions("alice").first()
            .associate { LocalDate.parse(it.date) to it.durationSeconds }

        assertEquals(saved, live)
    }

    @Test
    fun readingItChangesNothing() = runBlocking {
        val before = repo.start("alice", "DSA")
        time.advance(45_000)
        repo.activeSecondsOn(oct9)
        assertEquals(before, repo.current())
    }
}
