package com.example.zenith.viewmodel

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.sync.SyncScheduler
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// The History flow end to end against a real in-memory database: list, delete, undo, commit.
class HistoryViewModelTest {

    private class CountingScheduler : SyncScheduler {
        var requests = 0
        override fun requestSync() { requests++ }
    }

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var scheduler: CountingScheduler
    private lateinit var vm: HistoryViewModel
    private val today = LocalDate.now().toString()

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice")
        scheduler = CountingScheduler()
        val date = FakeCurrentDate(LocalDate.now())
        val repo = StudyRepository(db, owner, date)
        vm = HistoryViewModel(repo, scheduler, date)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun add(client: String, seconds: Int, start: Long = 1_000) =
        db.sessionDao.insertSession(
            StudySession(category = "DSA", durationSeconds = seconds, startTime = start, endTime = start + 1, date = today, ownerUid = "alice", clientSessionId = client)
        )

    private suspend fun awaitSessionCount(n: Int) = withTimeout(5_000) {
        vm.days.first { it.sumOf { d -> d.sessions.size } == n }
    }

    @Test
    fun deleteHidesTheSessionAndOffersUndoWithoutSyncingYet() = runBlocking<Unit> {
        add("a", 600)
        add("b", 300, start = 5_000)
        val entry = awaitSessionCount(2).single().sessions.first { it.key == "a" }

        vm.delete(entry)

        awaitSessionCount(1)
        withTimeout(5_000) { vm.pendingUndo.first { it != null } }
        assertEquals("a", vm.pendingUndo.value!!.key)
        assertEquals("no sync until the undo window has passed", 0, scheduler.requests)
    }

    @Test
    fun undoBringsTheSessionBack() = runBlocking<Unit> {
        add("a", 600)
        val entry = awaitSessionCount(1).single().sessions.single()
        vm.delete(entry)
        awaitSessionCount(0)
        withTimeout(5_000) { vm.pendingUndo.first { it != null } }

        vm.undo()

        awaitSessionCount(1)
        assertNull(vm.pendingUndo.value)
    }

    // Review finding: a note edited here only reached the cloud copy on the next trigger, so wiping
    // the phone right after losing the edit. Every edit that the backup carries requests a sync.
    @Test
    fun editingANoteRequestsASync() = runBlocking<Unit> {
        add("a", 600)
        val entry = awaitSessionCount(1).single().sessions.single()

        vm.editNote(entry, "revised graphs")

        withTimeout(5_000) { while (scheduler.requests == 0) kotlinx.coroutines.delay(20) }
        assertEquals(1, scheduler.requests)
    }

    @Test
    fun committingTheDeleteRequestsASyncAndClosesUndo() = runBlocking<Unit> {
        add("a", 600)
        val entry = awaitSessionCount(1).single().sessions.single()
        vm.delete(entry)
        withTimeout(5_000) { vm.pendingUndo.first { it != null } }

        vm.commitDelete()

        assertNull(vm.pendingUndo.value)
        assertEquals(1, scheduler.requests)
        assertEquals(0, awaitSessionCount(0).size)
    }

    @Test
    fun deletingASecondSessionCommitsTheFirstOne() = runBlocking<Unit> {
        add("a", 600)
        add("b", 300, start = 5_000)
        val days = awaitSessionCount(2)
        val a = days.single().sessions.first { it.key == "a" }
        val b = days.single().sessions.first { it.key == "b" }

        vm.delete(a)
        withTimeout(5_000) { vm.pendingUndo.first { it?.key == "a" } }
        vm.delete(b)
        withTimeout(5_000) { vm.pendingUndo.first { it?.key == "b" } }

        assertEquals("the first delete became final and was synced", 1, scheduler.requests)
        awaitSessionCount(0)
    }

    @Test
    fun editingCategoryAndNoteShowsUpInTheList() = runBlocking<Unit> {
        add("a", 600)
        val entry = awaitSessionCount(1).single().sessions.single()

        vm.editCategory(entry, "OS")
        vm.editNote(entry, "graphs")

        val updated = withTimeout(5_000) {
            vm.days.first { d -> d.singleOrNull()?.sessions?.singleOrNull()?.let { it.category == "OS" && it.note == "graphs" } == true }
        }
        assertNotNull(updated)
    }
}
