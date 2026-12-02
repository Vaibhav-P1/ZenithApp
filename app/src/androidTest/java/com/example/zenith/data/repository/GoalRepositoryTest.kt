package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.domain.goals.DailyGoalLimits
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GoalRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var date: FakeCurrentDate
    private lateinit var study: StudyRepository
    private lateinit var goals: GoalRepository

    private val day = LocalDate.of(2026, 10, 17)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice")
        date = FakeCurrentDate(day)
        study = StudyRepository(db, owner, date)
        goals = GoalRepository(db, owner, study, date)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(uid: String, seconds: Int, on: LocalDate, client: String) =
        db.sessionDao.insertSession(
            StudySession(
                category = "DSA", durationSeconds = seconds, startTime = 1, endTime = 2, date = on.toString(),
                ownerUid = uid, clientSessionId = client
            )
        )

    @Test
    fun withoutAGoalTheDefaultAppliesTo() = runBlocking {
        assertEquals(60, goals.goalMinutes().first())
    }

    @Test
    fun aSavedGoalIsReadBack() = runBlocking {
        assertTrue(goals.setGoalMinutes(90))
        assertEquals(90, goals.goalMinutes().first())
    }

    @Test
    fun goalsAreClampedIntoTheAllowedRange() = runBlocking {
        goals.setGoalMinutes(1)
        assertEquals(DailyGoalLimits.MIN_MINUTES, goals.goalMinutes().first())
        goals.setGoalMinutes(10_000)
        assertEquals(DailyGoalLimits.MAX_MINUTES, goals.goalMinutes().first())
    }

    @Test
    fun eachAccountHasItsOwnGoal() = runBlocking {
        goals.setGoalMinutes(120)
        owner.signIn("bob")
        assertEquals(60, goals.goalMinutes().first())
        goals.setGoalMinutes(30)
        owner.signIn("alice")
        assertEquals(120, goals.goalMinutes().first())
    }

    @Test
    fun signedOutUsesTheDefaultAndCannotSave() = runBlocking {
        owner.signIn(null)
        assertFalse(goals.setGoalMinutes(45))
        assertEquals(60, goals.goalMinutes().first())
        owner.signIn("alice")
        assertEquals(60, goals.goalMinutes().first())
    }

    // ── First sign-in goal sheet (Part 5): shown while the account has never chosen a goal ──

    @Test
    fun hasChosenGoalIsNullWhenSignedOut() = runBlocking {
        owner.signIn(null)
        assertNull(goals.hasChosenGoal().first())
    }

    @Test
    fun hasChosenGoalIsFalseUntilSet() = runBlocking {
        assertEquals(false, goals.hasChosenGoal().first())
        goals.setGoalMinutes(90)
        assertEquals(true, goals.hasChosenGoal().first())
    }

    @Test
    fun goalChoiceIsPerAccount() = runBlocking {
        goals.setGoalMinutes(90)
        owner.signIn("bob")
        assertEquals(false, goals.hasChosenGoal().first())
        owner.signIn("alice")
        assertEquals(true, goals.hasChosenGoal().first())
    }

    @Test
    fun progressUsesTodaysTotalAgainstTheGoal() = runBlocking {
        goals.setGoalMinutes(60)
        add("alice", 1800, day, "a")
        add("alice", 9000, day.minusDays(1), "yesterday")   // not today
        add("bob", 9000, day, "b")                           // someone else

        val p = goals.todayProgress().first()
        assertEquals(3600, p.goalSeconds)
        assertEquals(1800, p.studiedSeconds)
        assertEquals(0.5f, p.fraction, 0.0001f)
    }

    @Test
    fun progressFollowsTheCalendarAtMidnight() = runBlocking {
        add("alice", 1800, day, "a")
        assertEquals(1800, goals.todayProgress().first().studiedSeconds)

        date.set(day.plusDays(1))
        assertEquals(0, goals.todayProgress().first().studiedSeconds)
    }

    @Test
    fun deletedSessionsDoNotCountTowardTheGoal() = runBlocking {
        add("alice", 4000, day, "a")
        assertTrue(goals.todayProgress().first().isMet)

        val row = db.sessionDao.getAllSessions("alice").first().single()
        study.deleteSession(row)

        assertFalse(goals.todayProgress().first().isMet)
    }

    @Test
    fun goalStreakCountsConsecutiveDaysAtOrAboveTheGoal() = runBlocking {
        goals.setGoalMinutes(60)
        add("alice", 3600, day.minusDays(2), "d2")
        add("alice", 4000, day.minusDays(1), "d1")
        // today has not reached the goal yet: the run ending yesterday still counts
        add("alice", 600, day, "d0")

        assertEquals(2, goals.goalStreak().first())

        add("alice", 3000, day, "d0b")   // today now totals 3600
        assertEquals(3, goals.goalStreak().first())
    }

    @Test
    fun aDayBelowTheGoalBreaksTheGoalStreak() = runBlocking {
        goals.setGoalMinutes(60)
        add("alice", 4000, day.minusDays(3), "a")
        add("alice", 100, day.minusDays(2), "b")     // below goal
        add("alice", 4000, day.minusDays(1), "c")
        assertEquals(1, goals.goalStreak().first())
    }

    @Test
    fun raisingTheGoalReEvaluatesTheStreak() = runBlocking {
        goals.setGoalMinutes(30)
        add("alice", 2400, day.minusDays(1), "a")
        assertEquals(1, goals.goalStreak().first())

        goals.setGoalMinutes(60)
        assertEquals(0, goals.goalStreak().first())
    }

    @Test
    fun goalStreakIsScopedToTheAccount() = runBlocking {
        add("bob", 9000, day, "b")
        assertEquals(0, goals.goalStreak().first())
    }
}
