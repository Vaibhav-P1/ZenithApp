package com.example.zenith.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class StudyRepositoryHistoryTest {

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var repo: StudyRepository

    private val today = LocalDate.now().toString()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice")
        repo = StudyRepository(db, owner, FakeCurrentDate(LocalDate.now()))
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(
        uid: String, category: String, seconds: Int, date: String = today,
        clientId: String? = null, segment: Int = 0, note: String = ""
    ): StudySession {
        db.sessionDao.insertSession(
            StudySession(
                category = category, durationSeconds = seconds, startTime = 1, endTime = 2, date = date,
                ownerUid = uid, clientSessionId = clientId, segmentIndex = segment, note = note
            )
        )
        return db.sessionDao.getAllSessions(uid).first().first { it.clientSessionId == clientId && it.segmentIndex == segment && it.durationSeconds == seconds }
    }

    private suspend fun syncState(uid: String) = db.syncStateDao.get(uid)

    private fun deletedAtOf(id: Int): Long? =
        db.openHelper.readableDatabase.query("SELECT deletedAt FROM study_sessions WHERE id = $id").use {
            it.moveToFirst(); if (it.isNull(0)) null else it.getLong(0)
        }

    // ── Delete ──────────────────────────────────────────────────────────────

    @Test
    fun deletedSessionDisappearsFromEveryStatistic() = runBlocking {
        val keep = add("alice", "DSA", 600, clientId = "keep")
        val gone = add("alice", "OS", 300, clientId = "gone")

        assertTrue(repo.deleteSession(gone))

        assertEquals(600, repo.getTodaySeconds().first())
        assertEquals(600, repo.getWeekSeconds().first())
        assertEquals(600, repo.getMonthSeconds().first())
        assertEquals(600, repo.getTotalSecondsAllTime().first())
        assertEquals(listOf(keep.id), repo.getAllSessions().first().map { it.id })
        assertEquals(listOf(keep.id), repo.getTodaySessions().first().map { it.id })
        assertEquals(listOf("DSA"), repo.getTodayCategoryBreakdown().first().map { it.category })
        assertEquals(listOf("DSA"), repo.getAllCategoryTotals().first().map { it.category })
    }

    @Test
    fun deletingTheOnlySessionOfADayRemovesThatDayFromStreakDates() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "only")
        assertEquals(listOf(today), repo.getAllStudyDates().first())

        repo.deleteSession(s)

        assertEquals(emptyList<String>(), repo.getAllStudyDates().first())
        assertEquals(0, repo.currentStreak().first())
    }

    @Test
    fun deletingASplitSessionRemovesEverySegment() = runBlocking {
        val first = add("alice", "DSA", 100, date = "2026-10-01", clientId = "split", segment = 0)
        add("alice", "DSA", 200, date = "2026-10-02", clientId = "split", segment = 1)

        assertTrue(repo.deleteSession(first))

        assertEquals(0, repo.getTotalSecondsAllTime().first())
        assertTrue(repo.getAllSessions().first().isEmpty())
    }

    @Test
    fun deleteIsMarkedForSyncAndAllowsTheCloudTotalToDrop() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        db.syncStateDao.insertIfAbsent(SyncState("alice", dirty = false, lastSyncedAt = 5, lastError = null))
        db.syncStateDao.insertIfAbsent(SyncState("bob", dirty = false, lastSyncedAt = 5, lastError = null))

        repo.deleteSession(s)

        val alice = syncState("alice")!!
        assertTrue(alice.dirty)
        assertTrue(alice.allowDecrease)
        val bob = syncState("bob")!!
        assertFalse(bob.dirty)
        assertFalse(bob.allowDecrease)
    }

    @Test
    fun deleteCreatesSyncStateWhenTheAccountHasNone() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        repo.deleteSession(s)
        assertTrue(syncState("alice")!!.dirty)
    }

    @Test
    fun deleteWorksForALegacyStyleRowWithoutClientSessionId() = runBlocking {
        val s = add("alice", "DSA", 600)
        val other = add("alice", "OS", 300, clientId = null).let { it }
        assertTrue(repo.deleteSession(s))
        assertEquals(listOf(other.id), repo.getAllSessions().first().map { it.id })
    }

    @Test
    fun anotherAccountCannotDeleteMySession() = runBlocking {
        val bobs = add("bob", "DSA", 600, clientId = "bobs")
        owner.signIn("alice")

        assertFalse(repo.deleteSession(bobs))

        owner.signIn("bob")
        assertEquals(600, repo.getTotalSecondsAllTime().first())
    }

    @Test
    fun signedOutCannotDelete() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        owner.signIn(null)
        assertFalse(repo.deleteSession(s))
        owner.signIn("alice")
        assertEquals(600, repo.getTotalSecondsAllTime().first())
    }

    @Test
    fun aReplayedFinalizeCannotBringBackADeletedSegment() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        repo.deleteSession(s)

        db.sessionDao.insertSegmentsIgnoringDuplicates(
            listOf(StudySession(category = "DSA", durationSeconds = 600, startTime = 1, endTime = 2, date = today, ownerUid = "alice", clientSessionId = "c", segmentIndex = 0))
        )

        assertEquals(0, repo.getTotalSecondsAllTime().first())
    }

    // ── Restore (undo) ──────────────────────────────────────────────────────

    @Test
    fun restoreBringsTheSessionBackAndMarksSync() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        repo.deleteSession(s)
        db.syncStateDao.markSynced("alice", 99)

        assertTrue(repo.restoreSession(s))

        assertEquals(600, repo.getTotalSecondsAllTime().first())
        assertEquals(null, deletedAtOf(s.id))
        assertTrue(syncState("alice")!!.dirty)
    }

    @Test
    fun anotherAccountCannotRestoreMyDeletedSession() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        repo.deleteSession(s)

        owner.signIn("bob")
        assertFalse(repo.restoreSession(s))

        owner.signIn("alice")
        assertEquals(0, repo.getTotalSecondsAllTime().first())
    }

    // ── Edit ────────────────────────────────────────────────────────────────

    @Test
    fun categoryEditChangesEverySegmentAndKeepsTotals() = runBlocking {
        val first = add("alice", "DSA", 100, date = "2026-10-01", clientId = "split", segment = 0)
        add("alice", "DSA", 200, date = "2026-10-02", clientId = "split", segment = 1)
        db.syncStateDao.insertIfAbsent(SyncState("alice", dirty = false, lastSyncedAt = 5, lastError = null))

        assertEquals(EditResult.Success, repo.updateCategory(first, "  OS  "))

        val rows = repo.getAllSessions().first()
        assertEquals(listOf("OS", "OS"), rows.map { it.category })
        assertEquals(300, repo.getTotalSecondsAllTime().first())
        assertTrue(syncState("alice")!!.dirty)
        assertFalse(syncState("alice")!!.allowDecrease)
    }

    @Test
    fun categoryEditRejectsBlankAndTooLongNames() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        assertEquals(EditResult.Invalid, repo.updateCategory(s, "   "))
        assertEquals(EditResult.Invalid, repo.updateCategory(s, "x".repeat(21)))
        assertEquals(listOf("DSA"), repo.getAllSessions().first().map { it.category })
    }

    @Test
    fun noteEditChangesEverySegmentAndDoesNotTouchSync() = runBlocking {
        val first = add("alice", "DSA", 100, date = "2026-10-01", clientId = "split", segment = 0)
        add("alice", "DSA", 200, date = "2026-10-02", clientId = "split", segment = 1)
        db.syncStateDao.insertIfAbsent(SyncState("alice", dirty = false, lastSyncedAt = 5, lastError = null))

        assertEquals(EditResult.Success, repo.updateNote(first, "  revised graphs  "))

        assertEquals(listOf("revised graphs", "revised graphs"), repo.getAllSessions().first().map { it.note })
        assertFalse("a note does not change leaderboard totals", syncState("alice")!!.dirty)
    }

    // ── Cloud backup bookkeeping (Part 6): a row is dirty when updatedAt > syncedAt ──

    @Test
    fun noteEditMakesTheRowDirtyAgain() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        val stored = db.sessionDao.dirtyRows("alice", 10).single()
        db.sessionDao.markSynced(stored.id, stored.updatedAt)
        assertEquals(0, db.sessionDao.dirtyCount("alice"))

        assertEquals(EditResult.Success, repo.updateNote(s, "new note"))

        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun deleteAndUndoBothMakeTheRowDirty() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        val stored = db.sessionDao.dirtyRows("alice", 10).single()
        db.sessionDao.markSynced(stored.id, stored.updatedAt)

        repo.deleteSession(s)
        assertEquals(1, db.sessionDao.dirtyCount("alice"))

        val afterDelete = db.sessionDao.dirtyRows("alice", 10).single()
        db.sessionDao.markSynced(afterDelete.id, afterDelete.updatedAt)
        assertEquals(0, db.sessionDao.dirtyCount("alice"))

        repo.restoreSession(s)
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun categoryChangeMakesTheRowDirty() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        val stored = db.sessionDao.dirtyRows("alice", 10).single()
        db.sessionDao.markSynced(stored.id, stored.updatedAt)

        repo.updateCategory(s, "OS")

        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    // Review finding: if the cloud copy came from a phone whose clock is ahead (or this phone's clock
    // was set back), updatedAt could end up BELOW syncedAt and the edit would silently never upload.
    @Test
    fun anEditAfterTheClockWentBackwardsStillMakesTheRowDirty() = runBlocking {
        val future = System.currentTimeMillis() + 3_600_000
        db.sessionDao.insertSession(
            StudySession(category = "DSA", durationSeconds = 600, startTime = 1, endTime = 2, date = today, ownerUid = "alice",
                clientSessionId = "c", segmentIndex = 0, updatedAt = future, syncedAt = future)
        )
        val row = repo.getAllSessions().first().single()
        assertEquals(0, db.sessionDao.dirtyCount("alice"))

        repo.updateNote(row, "edited with a clock that is behind")
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
        db.sessionDao.dirtyRows("alice", 1).single().let { db.sessionDao.markSynced(it.id, it.updatedAt) }

        repo.deleteSession(row)
        assertEquals("a delete must be backed up too", 1, db.sessionDao.dirtyCount("alice"))
        db.sessionDao.dirtyRows("alice", 1).single().let { db.sessionDao.markSynced(it.id, it.updatedAt) }

        repo.restoreSession(row)
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
        db.sessionDao.dirtyRows("alice", 1).single().let { db.sessionDao.markSynced(it.id, it.updatedAt) }

        repo.updateCategory(row, "OS")
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun aRowEditedWhileItWasUploadingStaysDirty() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        val uploaded = db.sessionDao.dirtyRows("alice", 10).single()

        repo.updateNote(s, "typed during the upload")
        db.sessionDao.markSynced(uploaded.id, uploaded.updatedAt)   // the upload finishes with the OLD version

        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun noteEditRejectsTooLongNotesAndAllowsClearing() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c", note = "old")
        assertEquals(EditResult.Invalid, repo.updateNote(s, "x".repeat(StudyRepository.MAX_NOTE_LENGTH + 1)))
        assertEquals("old", repo.getAllSessions().first().single().note)

        assertEquals(EditResult.Success, repo.updateNote(s, ""))
        assertEquals("", repo.getAllSessions().first().single().note)
    }

    @Test
    fun aJustSavedSessionCanBeAnnotatedByItsClientSessionId() = runBlocking {
        add("alice", "DSA", 100, date = "2026-10-01", clientId = "just-saved", segment = 0)
        add("alice", "DSA", 200, date = "2026-10-02", clientId = "just-saved", segment = 1)
        add("alice", "OS", 50, clientId = "other")

        assertEquals(EditResult.Success, repo.updateNote("just-saved", "chapter 4"))

        val notes = repo.getAllSessions().first().associate { it.clientSessionId to it.note }
        assertEquals("chapter 4", notes["just-saved"])
        assertEquals("", notes["other"])
    }

    @Test
    fun annotatingByClientSessionIdIsScopedToTheSignedInAccount() = runBlocking {
        add("bob", "DSA", 100, clientId = "bobs")
        owner.signIn("alice")
        assertEquals(EditResult.NotFound, repo.updateNote("bobs", "nope"))
        owner.signIn("bob")
        assertEquals("", repo.getAllSessions().first().single().note)
    }

    @Test
    fun editsAreScopedToTheSignedInAccount() = runBlocking {
        val bobs = add("bob", "DSA", 600, clientId = "bobs", note = "mine")
        owner.signIn("alice")

        assertEquals(EditResult.NotFound, repo.updateCategory(bobs, "OS"))
        assertEquals(EditResult.NotFound, repo.updateNote(bobs, "hacked"))

        owner.signIn("bob")
        val row = repo.getAllSessions().first().single()
        assertEquals("DSA", row.category)
        assertEquals("mine", row.note)
    }

    @Test
    fun editingADeletedSessionIsNotFound() = runBlocking {
        val s = add("alice", "DSA", 600, clientId = "c")
        repo.deleteSession(s)
        assertEquals(EditResult.NotFound, repo.updateNote(s, "late"))
    }
}
