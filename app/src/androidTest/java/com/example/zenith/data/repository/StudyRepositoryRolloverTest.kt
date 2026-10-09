package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

// The same collected flow must follow the calendar: no re-subscribing, no restarting the app.
class StudyRepositoryRolloverTest {

    private lateinit var db: AppDatabase
    private lateinit var date: FakeCurrentDate
    private lateinit var repo: StudyRepository

    private val friday = LocalDate.of(2026, 10, 9)
    private val sunday = LocalDate.of(2026, 10, 11)
    private val monday = LocalDate.of(2026, 10, 12)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        date = FakeCurrentDate(friday)
        repo = StudyRepository(db, FakeOwner("alice"), date)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(day: LocalDate, seconds: Int, category: String = "DSA") =
        db.sessionDao.insertSession(
            StudySession(category = category, durationSeconds = seconds, startTime = 1, endTime = 2,
                date = day.toString(), ownerUid = "alice")
        )

    /** Collects [flow] on a background coroutine; [block] runs while it is being collected. */
    private fun <T> withCollected(flow: Flow<T>, block: suspend (latest: () -> T?) -> Unit) = runBlocking {
        var last: T? = null
        val job: Job = CoroutineScope(Dispatchers.IO).launch { flow.collect { last = it } }
        try { block { last } } finally { job.cancel() }
    }

    private suspend fun <T> awaitValue(latest: () -> T?, expected: T) {
        withTimeout(5_000) { while (latest() != expected) delay(10) }
        assertEquals(expected, latest())
    }

    @Test
    fun todayTotalMovesToTheNewDayAtMidnight() {
        withCollected(repo.getTodaySeconds()) { latest ->
            runBlocking { add(friday, 600); add(friday.plusDays(1), 300) }
            awaitValue(latest, 600)
            date.set(friday.plusDays(1))
            awaitValue(latest, 300)
        }
    }

    @Test
    fun weekTotalResetsOnMondayAndNotBefore() {
        runBlocking { add(LocalDate.of(2026, 10, 5), 100); add(sunday, 200); add(monday, 400) }
        date.set(sunday)
        withCollected(repo.getWeekSeconds()) { latest ->
            awaitValue(latest, 300)                 // Mon 5th + Sun 11th
            date.set(monday)
            awaitValue(latest, 400)                 // a new week starts with Monday 12th only
        }
    }

    @Test
    fun monthTotalResetsOnTheFirst() {
        val oct31 = LocalDate.of(2026, 10, 31)
        runBlocking { add(oct31, 100); add(LocalDate.of(2026, 11, 1), 50) }
        date.set(oct31)
        withCollected(repo.getMonthSeconds()) { latest ->
            awaitValue(latest, 100 + 0)
            date.set(LocalDate.of(2026, 11, 1))
            awaitValue(latest, 50)
        }
    }

    @Test
    fun monthTotalRollsOverTheNewYear() {
        val dec31 = LocalDate.of(2026, 12, 31)
        runBlocking { add(dec31, 70); add(LocalDate.of(2027, 1, 1), 30) }
        date.set(dec31)
        withCollected(repo.getMonthSeconds()) { latest ->
            awaitValue(latest, 70)
            date.set(LocalDate.of(2027, 1, 1))
            awaitValue(latest, 30)
        }
    }

    @Test
    fun todayCategoryBreakdownAndSessionsFollowTheDate() {
        runBlocking { add(friday, 60, "DSA"); add(friday.plusDays(1), 90, "OS") }
        withCollected(repo.getTodayCategoryBreakdown()) { latest ->
            awaitValue(latest, listOf(CategoryTotal("DSA", 60)))
            date.set(friday.plusDays(1))
            awaitValue(latest, listOf(CategoryTotal("OS", 90)))
        }
        date.set(friday)
        withCollected(repo.getTodaySessions()) { latest ->
            withTimeout(5_000) { while (latest()?.map { it.category } != listOf("DSA")) delay(10) }
            date.set(friday.plusDays(1))
            withTimeout(5_000) { while (latest()?.map { it.category } != listOf("OS")) delay(10) }
        }
    }

    @Test
    fun streakStaysAliveThroughTheMorningAfterAndBreaksTheDayAfter() {
        runBlocking { add(friday.minusDays(1), 60); add(friday, 60) }
        withCollected(repo.currentStreak()) { latest ->
            awaitValue(latest, 2)                    // studied Thu and Fri, today is Fri
            date.set(friday.plusDays(1))
            awaitValue(latest, 2)                    // Saturday morning: Thu-Fri still counts
            date.set(friday.plusDays(2))
            awaitValue(latest, 0)                    // Sunday: Saturday was skipped
        }
    }

    @Test
    fun streakCrossesTheYearBoundary() {
        val dec31 = LocalDate.of(2026, 12, 31)
        runBlocking { add(dec31, 60); add(LocalDate.of(2027, 1, 1), 60) }
        date.set(LocalDate.of(2027, 1, 1))
        withCollected(repo.currentStreak()) { latest -> awaitValue(latest, 2) }
    }

    @Test
    fun calculateStreakUsesTheCurrentDate() {
        date.set(LocalDate.of(2026, 10, 20))
        assertEquals(0, repo.calculateStreak(listOf("2026-10-09")))
        date.set(friday)
        assertEquals(1, repo.calculateStreak(listOf("2026-10-09")))
    }

    @Test
    fun exposesTheCalendarSoScreensCanFollowIt() {
        withCollected(repo.today) { latest ->
            awaitValue(latest, friday)
            date.set(monday)
            awaitValue(latest, monday)
        }
    }
}
