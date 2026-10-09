package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.StudySession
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

class StudyRepositoryScopingTest {

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var repo: StudyRepository

    private val today = LocalDate.now().toString()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner()
        repo = StudyRepository(db, owner, com.example.zenith.testutil.FakeCurrentDate(LocalDate.now()))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun addSession(uid: String, category: String, seconds: Int, date: String = today, clientId: String? = null, segment: Int = 0) =
        db.sessionDao.insertSession(
            StudySession(
                category = category, durationSeconds = seconds, startTime = 1, endTime = 2, date = date,
                ownerUid = uid, clientSessionId = clientId, segmentIndex = segment
            )
        )

    private suspend fun seedCategoryRow(uid: String, name: String, isDefault: Boolean) =
        db.categoryDao.insertCategory(Category(name = name, isDefault = isDefault, ownerUid = uid))

    // ── Study data isolation ────────────────────────────────────────────────

    @Test
    fun everyStatisticIsScopedToTheSignedInAccount() = runBlocking {
        addSession("alice", "DSA", 600)
        addSession("alice", "OS", 300, date = "2020-01-01")
        addSession("bob", "DSA", 5000)

        owner.signIn("alice")
        assertEquals(600, repo.getTodaySeconds().first())
        assertEquals(900, repo.getTotalSecondsAllTime().first())
        assertEquals(2, repo.getAllSessions().first().size)
        assertEquals(listOf("DSA"), repo.getTodaySessions().first().map { it.category })
        assertEquals(listOf("DSA"), repo.getTodayCategoryBreakdown().first().map { it.category })
        assertEquals(setOf(today, "2020-01-01"), repo.getAllStudyDates().first().toSet())
        assertEquals(setOf("DSA", "OS"), repo.getAllCategoryTotals().first().map { it.category }.toSet())
        assertEquals(600, repo.getWeekSeconds().first())

        owner.signIn("bob")
        assertEquals(5000, repo.getTodaySeconds().first())
        assertEquals(5000, repo.getTotalSecondsAllTime().first())
        assertEquals(1, repo.getAllSessions().first().size)
        assertEquals(listOf(today), repo.getAllStudyDates().first())
        assertEquals(5000, repo.getMonthSeconds().first())
    }

    @Test
    fun signedOutSeesNothing() = runBlocking {
        addSession("alice", "DSA", 600)
        addSession("", "DSA", 700)

        owner.signIn(null)
        assertEquals(0, repo.getTotalSecondsAllTime().first())
        assertEquals(0, repo.getTodaySeconds().first())
        assertTrue(repo.getAllSessions().first().isEmpty())
        assertTrue(repo.getAllStudyDates().first().isEmpty())
        assertTrue(repo.getAllCategories().first().isEmpty())
    }

    @Test
    fun flowsFollowAccountSwitchesWithoutBeingRecreated() = runBlocking {
        addSession("alice", "DSA", 100)
        addSession("bob", "DSA", 200)
        val liveTotal = repo.getTotalSecondsAllTime()

        owner.signIn("alice"); assertEquals(100, liveTotal.first())
        owner.signIn("bob");   assertEquals(200, liveTotal.first())
        owner.signIn(null);    assertEquals(0, liveTotal.first())
        owner.signIn("alice"); assertEquals(100, liveTotal.first())
    }

    @Test
    fun streakIsComputedFromTheSignedInAccountsDatesOnly() = runBlocking {
        val d0 = LocalDate.now()
        addSession("alice", "DSA", 60, date = d0.toString())
        addSession("alice", "DSA", 60, date = d0.minusDays(1).toString())
        addSession("bob", "DSA", 60, date = d0.toString())

        owner.signIn("alice"); assertEquals(2, repo.calculateStreak(repo.getAllStudyDates().first()))
        owner.signIn("bob");   assertEquals(1, repo.calculateStreak(repo.getAllStudyDates().first()))
    }

    // ── Legacy (unassigned) data ───────────────────────────────────────────

    @Test
    fun legacySessionsAreHiddenFromEveryAccountUntilClaimed() = runBlocking {
        addSession("", "DSA", 1200)

        owner.signIn("alice")
        assertEquals(0, repo.getTotalSecondsAllTime().first())
        owner.signIn("bob")
        assertEquals(0, repo.getTotalSecondsAllTime().first())

        val legacy = repo.legacyData().first()
        assertEquals(1, legacy.sessions)
        assertEquals(1200, legacy.seconds)
        assertFalse(legacy.isEmpty)
    }

    @Test
    fun claimMovesLegacySessionsToTheClaimingAccountOnly() = runBlocking {
        addSession("", "DSA", 1200, clientId = null)
        addSession("", "OS", 800)
        addSession("bob", "DSA", 50)

        owner.signIn("alice")
        val result = repo.claimLegacyData()!!

        assertEquals(2, result.sessions)
        assertEquals(2000, repo.getTotalSecondsAllTime().first())
        owner.signIn("bob")
        assertEquals(50, repo.getTotalSecondsAllTime().first())
        assertTrue(repo.legacyData().first().isEmpty)
        assertTrue(db.syncStateDao.get("alice")!!.dirty)
    }

    @Test
    fun secondClaimOrSecondAccountClaimsNothing() = runBlocking {
        addSession("", "DSA", 1200)
        owner.signIn("alice")
        repo.claimLegacyData()

        assertEquals(0, repo.claimLegacyData()!!.sessions)
        owner.signIn("bob")
        val bobClaim = repo.claimLegacyData()!!
        assertEquals(0, bobClaim.sessions)
        assertEquals(0, repo.getTotalSecondsAllTime().first())
    }

    @Test
    fun claimingWhileSignedOutDoesNothing() = runBlocking {
        addSession("", "DSA", 1200)
        owner.signIn(null)

        assertNull(repo.claimLegacyData())
        assertNull(repo.discardLegacyData())
        assertEquals(1, repo.legacyData().first().sessions)
    }

    @Test
    fun discardDeletesOnlyUnassignedData() = runBlocking {
        addSession("", "DSA", 1200)
        addSession("alice", "DSA", 300)
        seedCategoryRow("", "Old custom", isDefault = false)
        owner.signIn("alice")

        val discarded = repo.discardLegacyData()!!

        assertEquals(1, discarded.sessions)
        assertEquals(300, repo.getTotalSecondsAllTime().first())
        assertTrue(repo.legacyData().first().isEmpty)
        assertEquals(0, db.categoryDao.legacyCustomCategoryCount().first())
    }

    @Test
    fun legacyCustomCategoriesGoToTheClaimerAndLegacyBuiltInsAreRemoved() = runBlocking {
        seedCategoryRow("", "DSA", isDefault = true)
        seedCategoryRow("", "Chemistry", isDefault = false)
        seedCategoryRow("", "Physics", isDefault = false)
        owner.signIn("alice")
        repo.addCategory("Physics")                       // alice already has her own "Physics"

        val result = repo.claimLegacyData()!!

        assertEquals(1, result.categories)                // only Chemistry moved; duplicate Physics dropped
        val names = repo.getAllCategories().first().map { it.name }
        assertTrue(names.contains("Chemistry"))
        assertEquals(1, names.count { it == "Physics" })
        assertEquals(0, db.categoryDao.getAllCategories("").first().size)
    }

    // ── Categories ───────────────────────────────────────────────────────

    @Test
    fun seedingGivesEachAccountItsOwnBuiltInCategories() = runBlocking {
        owner.signIn("alice"); repo.seedDefaultCategories()
        owner.signIn("bob");   repo.seedDefaultCategories()

        val defaults = com.example.zenith.data.local.database.DEFAULT_CATEGORIES
        owner.signIn("alice"); assertEquals(defaults, repo.getAllCategories().first().map { it.name })
        owner.signIn("bob");   assertEquals(defaults, repo.getAllCategories().first().map { it.name })
        assertTrue(repo.getAllCategories().first().all { it.ownerUid == "bob" && it.isDefault })
    }

    @Test
    fun seedingIsIdempotentAndRemovesOnlyLegacyBuiltIns() = runBlocking {
        seedCategoryRow("", "DSA", isDefault = true)
        owner.signIn("alice")
        repo.seedDefaultCategories()
        repo.seedDefaultCategories()

        assertEquals(com.example.zenith.data.local.database.DEFAULT_CATEGORIES.size, repo.getAllCategories().first().size)
        assertEquals(0, db.categoryDao.getAllCategories("").first().size)
    }

    @Test
    fun deletingACategoryAffectsOnlyTheSignedInAccount() = runBlocking {
        owner.signIn("alice"); repo.seedDefaultCategories()
        owner.signIn("bob");   repo.seedDefaultCategories()

        owner.signIn("alice")
        val os = repo.getAllCategories().first().first { it.name == "OS" }
        repo.deleteCategory(os)

        assertFalse(repo.getAllCategories().first().any { it.name == "OS" })
        owner.signIn("bob")
        assertTrue(repo.getAllCategories().first().any { it.name == "OS" })
    }

    @Test
    fun anAccountCannotDeleteAnotherAccountsCategory() = runBlocking {
        owner.signIn("alice"); repo.addCategory("Secret")
        val secret = repo.getAllCategories().first().first { it.name == "Secret" }

        owner.signIn("bob")
        repo.deleteCategory(secret)

        owner.signIn("alice")
        assertTrue(repo.getAllCategories().first().any { it.name == "Secret" })
    }

    @Test
    fun customCategoriesArePrivateAndNamesMayRepeatAcrossAccounts() = runBlocking {
        owner.signIn("alice"); assertEquals(AddCategoryResult.Success, repo.addCategory("Physics"))
        owner.signIn("bob")
        assertFalse(repo.getAllCategories().first().any { it.name == "Physics" })
        assertEquals(AddCategoryResult.Success, repo.addCategory("Physics"))
        assertEquals(AddCategoryResult.Duplicate, repo.addCategory("physics"))   // case-insensitive within an account
    }

    @Test
    fun builtInNamesAreReservedWithinAnAccount() = runBlocking {
        owner.signIn("alice"); repo.seedDefaultCategories()
        assertEquals(AddCategoryResult.Duplicate, repo.addCategory("dsa"))
    }

    @Test
    fun duplicateCleanupNeverTouchesAnotherAccount() = runBlocking {
        // Two rows with the same name can exist for bob only through legacy bugs; alice's cleanup must not touch them.
        seedCategoryRow("bob", "Algebra", isDefault = false)
        seedCategoryRow("alice", "Algebra", isDefault = false)
        owner.signIn("alice")
        repo.seedDefaultCategories()

        assertEquals(1, db.categoryDao.getAllCategories("bob").first().count { it.name == "Algebra" })
        assertEquals(1, db.categoryDao.getAllCategories("alice").first().count { it.name == "Algebra" })
    }

    @Test
    fun addingACategoryWhileSignedOutIsRejected() = runBlocking {
        owner.signIn(null)
        assertEquals(AddCategoryResult.NotSignedIn, repo.addCategory("Physics"))
    }
}
