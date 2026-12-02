package com.example.zenith.data.remote

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.remote.backup.BackupGate
import com.example.zenith.data.remote.backup.BackupRead
import com.example.zenith.data.remote.backup.BackupSettings
import com.example.zenith.data.remote.backup.BackupSyncer
import com.example.zenith.data.remote.backup.RestoreMarker
import com.example.zenith.data.remote.backup.SessionBackupGateway
import com.example.zenith.data.remote.backup.SessionDoc
import com.example.zenith.data.repository.GoalRepository
import com.example.zenith.data.repository.StudyRepository
import com.example.zenith.domain.sync.SyncResult
import com.example.zenith.testutil.FakeCurrentDate
import com.example.zenith.testutil.FakeOwner
import com.example.zenith.domain.model.LeaderboardPeriod
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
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

// A cloud in memory: documents per account, with switchable failures.
internal class FakeBackupGateway : SessionBackupGateway {
    val sessions = mutableMapOf<String, MutableMap<String, SessionDoc>>()
    val settings = mutableMapOf<String, BackupSettings>()
    var readOutcome: BackupRead? = null
    var writeOutcome: GatewayWrite = GatewayWrite.Ok
    var hang = false
    val sessionWrites = mutableListOf<Pair<String, List<SessionDoc>>>()   // uid to the docs of one batch
    val settingsWrites = mutableListOf<Pair<String, BackupSettings>>()
    var fetches = 0
    val deniedKeys = mutableSetOf<String>()    // documents the rules would refuse (a batch containing one is refused whole)
    var fetchDelayMs = 0L

    override suspend fun fetchAll(uid: String): BackupRead {
        fetches++
        if (hang) CompletableDeferred<Unit>().await()
        if (fetchDelayMs > 0) kotlinx.coroutines.delay(fetchDelayMs)
        return readOutcome ?: BackupRead.Ok(sessions[uid]?.values?.toList() ?: emptyList(), settings[uid])
    }

    override suspend fun writeSessions(uid: String, docs: List<SessionDoc>): GatewayWrite {
        if (hang) CompletableDeferred<Unit>().await()
        sessionWrites += uid to docs
        if (writeOutcome != GatewayWrite.Ok) return writeOutcome
        if (docs.any { it.key in deniedKeys }) return GatewayWrite.Denied
        docs.forEach { sessions.getOrPut(uid) { mutableMapOf() }[it.key] = it }
        return GatewayWrite.Ok
    }

    override suspend fun writeSettings(uid: String, settings: BackupSettings, updatedAt: Long): GatewayWrite {
        if (hang) CompletableDeferred<Unit>().await()
        settingsWrites += uid to settings
        if (writeOutcome == GatewayWrite.Ok) this.settings[uid] = settings
        return writeOutcome
    }
}

// "Restored on this install" marker kept outside Android's own backup, in memory for the tests.
internal class FakeRestoreMarker : RestoreMarker {
    private val set = mutableSetOf<String>()
    override fun isSet(uid: String) = uid in set
    override fun set(uid: String) { set += uid }
    override fun clear(uid: String) { set -= uid }
    fun clear() = set.clear()
}

// A minimal leaderboard cloud for the tests that run both syncers together.
private class BoardFake : LeaderboardGateway {
    val cloud = mutableMapOf<String, Long>()
    val writes = mutableListOf<List<EntryWrite>>()
    override suspend fun read(userId: String, periodKeys: List<String>): GatewayRead =
        GatewayRead.Ok(periodKeys.mapNotNull { k -> cloud[k]?.let { k to it } }.toMap())
    override suspend fun write(entries: List<EntryWrite>): GatewayWrite {
        writes += entries
        entries.forEach { cloud[it.periodKey] = it.totalSeconds }
        return GatewayWrite.Ok
    }
}

class BackupSyncerTest {

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var gateway: FakeBackupGateway
    private lateinit var syncer: BackupSyncer
    private lateinit var repo: StudyRepository
    private lateinit var goals: GoalRepository
    private lateinit var gate: BackupGate

    private val today = LocalDate.of(2026, 10, 9)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice", displayName = "Alice")
        val date = FakeCurrentDate(today)
        repo = StudyRepository(db, owner, date)
        goals = GoalRepository(db, owner, repo, date)
        gateway = FakeBackupGateway()
        gate = BackupGate()
        marker = FakeRestoreMarker()
        syncer = BackupSyncer(
            db, owner, gateway, timeoutMs = 300, nowMs = { 1_000L }, gate = gate,
            marker = marker, isOnline = { online }
        )
    }

    @After
    fun tearDown() = db.close()

    private var online = true
    private lateinit var marker: FakeRestoreMarker

    // The upload path assumes the account's backup was already merged into this install.
    private suspend fun restored(uid: String) {
        db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = false, lastSyncedAt = 0, lastError = null, backupRestored = true))
        marker.set(uid)
    }

    private suspend fun add(uid: String, id: String, seconds: Int = 600, note: String = "", segment: Int = 0, clientId: String? = id) =
        db.sessionDao.insertSession(
            StudySession(
                category = "DSA", durationSeconds = seconds, startTime = id.hashCode().toLong().let { if (it < 0) -it else it } + 1,
                endTime = 2_000_000_000L, note = note, date = "2026-10-09", ownerUid = uid, clientSessionId = clientId,
                segmentIndex = segment, zoneId = "UTC"
            )
        )

    // ── Upload ──────────────────────────────────────────────────────────────

    @Test
    fun uploadsDirtyRowsInChunksOf400() = runBlocking {
        restored("alice")
        repeat(450) { add("alice", "s$it") }

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals(listOf(400, 50), gateway.sessionWrites.map { it.second.size })
        assertEquals(450, gateway.sessions["alice"]!!.size)
        assertEquals(0, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun uploadedRowsAreNotUploadedAgain() = runBlocking {
        restored("alice")
        add("alice", "one")
        syncer.syncIfDirty()
        val writesAfterFirst = gateway.sessionWrites.size

        assertEquals(SyncResult.NothingToSync, syncer.syncIfDirty())

        assertEquals(writesAfterFirst, gateway.sessionWrites.size)
    }

    @Test
    fun editAfterSyncUploadsAgainWithTheNewNote() = runBlocking {
        restored("alice")
        add("alice", "one")
        syncer.syncIfDirty()
        val row = repo.getAllSessions().first().single()

        repo.updateNote(row, "revised graphs")
        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals("revised graphs", gateway.sessions["alice"]!!.values.single().note)
    }

    @Test
    fun legacyRowsAreNotUploadedUntilClaimed() = runBlocking {
        restored("alice")
        add("", "old")

        syncer.syncIfDirty()
        assertTrue(gateway.sessionWrites.isEmpty())

        repo.claimLegacyData()
        assertEquals(SyncResult.Synced, syncer.syncIfDirty())
        assertEquals(1, gateway.sessions["alice"]!!.size)
    }

    @Test
    fun aDeletedRowUploadsWithItsDeletedAt() = runBlocking {
        restored("alice")
        add("alice", "one")
        syncer.syncIfDirty()
        repo.deleteSession(repo.getAllSessions().first().single())

        syncer.syncIfDirty()

        assertNotNull(gateway.sessions["alice"]!!.values.single().deletedAt)
    }

    @Test
    fun anUndoneDeleteUploadsWithoutDeletedAt() = runBlocking {
        restored("alice")
        add("alice", "one")
        val row = repo.getAllSessions().first().single()
        repo.deleteSession(row)
        syncer.syncIfDirty()

        repo.restoreSession(row)
        syncer.syncIfDirty()

        assertNull(gateway.sessions["alice"]!!.values.single().deletedAt)
    }

    @Test
    fun offlineKeepsRowsDirtyAndALaterRunUploadsThem() = runBlocking {
        restored("alice")
        add("alice", "one")
        gateway.writeOutcome = GatewayWrite.Offline

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())
        assertEquals(1, db.sessionDao.dirtyCount("alice"))

        gateway.writeOutcome = GatewayWrite.Ok
        assertEquals(SyncResult.Synced, syncer.syncIfDirty())
        assertEquals(0, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun deniedReturnsFailedAndKeepsRowsDirty() = runBlocking {
        restored("alice")
        add("alice", "one")
        gateway.writeOutcome = GatewayWrite.Denied

        assertEquals(SyncResult.Failed("PERMISSION_DENIED"), syncer.syncIfDirty())
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun aHangingCloudCountsAsOffline() = runBlocking {
        restored("alice")
        add("alice", "one")
        gateway.hang = true

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    // ── Settings ────────────────────────────────────────────────────────────

    @Test
    fun settingsAreUploadedOnlyWhenTheyChange() = runBlocking {
        restored("alice")
        repo.addCategory("Art")
        goals.setGoalMinutes(90)

        syncer.syncIfDirty()
        assertEquals(1, gateway.settingsWrites.size)
        assertEquals(BackupSettings(listOf("Art"), 90), gateway.settingsWrites.single().second)

        syncer.syncIfDirty()
        assertEquals("unchanged settings are not rewritten", 1, gateway.settingsWrites.size)

        goals.setGoalMinutes(120)
        syncer.syncIfDirty()
        assertEquals(2, gateway.settingsWrites.size)
        assertEquals(120, gateway.settings["alice"]!!.goalMinutes)
    }

    @Test
    fun builtInSubjectsAreNotPartOfTheBackup() = runBlocking {
        restored("alice")
        repo.seedDefaultCategories()
        repo.addCategory("Art")

        syncer.syncIfDirty()

        assertEquals(listOf("Art"), gateway.settings["alice"]!!.customCategories)
    }


    // ── Restore (Part 6) ────────────────────────────────────────────────────

    private fun doc(
        id: String, seconds: Int = 600, category: String = "DSA", note: String = "", updatedAt: Long = 5_000,
        deletedAt: Long? = null, segment: Int = 0, interrupted: Boolean = false, zone: String = "UTC"
    ) = SessionDoc(
        key = "${id}_$segment", category = category, durationSeconds = seconds, startTime = 1_000L + id.hashCode().let { if (it < 0) -it else it },
        endTime = 2_000_000_000L, note = note, date = "2026-10-01", zoneId = zone, interrupted = interrupted,
        clientSessionId = id, segmentIndex = segment, deletedAt = deletedAt, updatedAt = updatedAt
    )

    private fun putRemote(uid: String, vararg docs: SessionDoc) {
        docs.forEach { gateway.sessions.getOrPut(uid) { mutableMapOf() }[it.key] = it }
    }

    private fun allRows(uid: String): List<List<Any?>> =
        db.openHelper.readableDatabase.query("SELECT clientSessionId, note, deletedAt, interrupted, zoneId, category FROM study_sessions WHERE ownerUid = '$uid' ORDER BY clientSessionId").use { c ->
            buildList { while (c.moveToNext()) add(listOf(c.getString(0), c.getString(1), if (c.isNull(2)) null else c.getLong(2), c.getInt(3), c.getString(4), c.getString(5))) }
        }

    @Test
    fun restoreOnAnEmptyPhoneBringsEverythingBack() = runBlocking {
        putRemote(
            "alice",
            doc("a", note = "chapter 4", interrupted = true, zone = "Asia/Kolkata"),
            doc("b", seconds = 300, category = "OS"),
            doc("c", deletedAt = 7_000, updatedAt = 7_000)
        )

        val result = syncer.syncIfDirty()

        assertEquals(SyncResult.Synced, result)
        assertTrue(db.syncStateDao.get("alice")!!.backupRestored)
        val rows = allRows("alice")
        assertEquals(3, rows.size)
        assertEquals(listOf<Any?>("a", "chapter 4", null, 1, "Asia/Kolkata", "DSA"), rows[0])
        assertEquals(7_000L, rows[2][2])                                   // the tombstone came back too
        assertEquals(900, repo.getTotalSecondsAllTime().first())            // deleted rows do not count
        assertEquals("chapter 4", repo.getAllSessions().first().first { it.clientSessionId == "a" }.note)
    }

    @Test
    fun restoredRowsAreNotDirtyAndAreNotUploadedBack() = runBlocking {
        putRemote("alice", doc("a"), doc("b"))

        syncer.syncIfDirty()

        assertEquals(0, db.sessionDao.dirtyCount("alice"))
        assertTrue("nothing to send back", gateway.sessionWrites.isEmpty())
    }

    @Test
    fun restoreEnsuresSubjectsAndTheGoal() = runBlocking {
        putRemote("alice", doc("a", category = "Physics"), doc("b", category = "DSA"))
        gateway.settings["alice"] = BackupSettings(listOf("Art"), 120)

        syncer.syncIfDirty()

        val names = db.categoryDao.getAllCategories("alice").first().associate { it.name to it.isDefault }
        assertEquals(false, names["Physics"])      // a custom subject that only existed in sessions
        assertEquals(false, names["Art"])          // a custom subject from the settings document
        assertFalse("built-ins are seeded by the app, not restored as custom", names.containsKey("DSA"))
        assertEquals(120, goals.goalMinutes().first())
    }

    @Test
    fun theGoalIsNotOverwrittenWhenTheAccountAlreadyHasOne() = runBlocking {
        goals.setGoalMinutes(45)
        gateway.settings["alice"] = BackupSettings(emptyList(), 120)

        syncer.syncIfDirty()

        assertEquals(45, goals.goalMinutes().first())
    }

    @Test
    fun localNewerWinsAndIsUploaded() = runBlocking {
        add("alice", "x", note = "mine")                                   // updatedAt = now, dirty
        putRemote("alice", doc("x", note = "theirs", updatedAt = 5_000))

        syncer.syncIfDirty()

        assertEquals("mine", repo.getAllSessions().first().single().note)
        assertEquals("the newer local note reaches the cloud", "mine", gateway.sessions["alice"]!!.values.single().note)
        assertEquals(1, allRows("alice").size)                              // no duplicate row
    }

    @Test
    fun newerRemoteTakesTheRemoteEdit() = runBlocking {
        db.sessionDao.insertSession(
            StudySession(category = "DSA", durationSeconds = 600, startTime = 10, endTime = 20, note = "old", date = "2026-10-01",
                ownerUid = "alice", clientSessionId = "x", segmentIndex = 0, updatedAt = 5_000, syncedAt = 5_000)
        )
        putRemote("alice", doc("x", note = "edited on the other phone", category = "OS", updatedAt = 8_000))

        syncer.syncIfDirty()

        val row = repo.getAllSessions().first().single()
        assertEquals("edited on the other phone", row.note)
        assertEquals("OS", row.category)
        assertEquals(0, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun aRemoteDeleteRemovesALiveRowAndAllowsTheTotalToDrop() = runBlocking {
        db.sessionDao.insertSession(
            StudySession(category = "DSA", durationSeconds = 600, startTime = 10, endTime = 20, date = "2026-10-01",
                ownerUid = "alice", clientSessionId = "x", segmentIndex = 0, updatedAt = 5_000, syncedAt = 5_000)
        )
        putRemote("alice", doc("x", updatedAt = 7_000, deletedAt = 7_000))

        syncer.syncIfDirty()

        assertEquals(0, repo.getTotalSecondsAllTime().first())
        val state = db.syncStateDao.get("alice")!!
        assertTrue(state.allowDecrease)
        assertTrue(state.dirty)
    }

    @Test
    fun offlineRestoreStaysPendingAndALaterRunRestores() = runBlocking {
        putRemote("alice", doc("a"))
        gateway.readOutcome = BackupRead.Offline

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())
        assertFalse(db.syncStateDao.get("alice")!!.backupRestored)
        assertEquals(0, allRows("alice").size)

        gateway.readOutcome = null
        syncer.syncIfDirty()
        assertTrue(db.syncStateDao.get("alice")!!.backupRestored)
        assertEquals(1, allRows("alice").size)
    }

    @Test
    fun restoreRunsOnlyOncePerAccount() = runBlocking {
        putRemote("alice", doc("a"))

        syncer.syncIfDirty()
        syncer.syncIfDirty()

        assertEquals(1, gateway.fetches)
    }

    @Test
    fun aRefusedRestoreBlocksTheGateButNotForever() = runBlocking {
        gateway.readOutcome = BackupRead.Denied

        assertEquals(SyncResult.Failed("PERMISSION_DENIED"), syncer.syncIfDirty())
        assertTrue(gate.isBlocked("alice"))

        gateway.readOutcome = null
        syncer.syncIfDirty()
        assertFalse(gate.isBlocked("alice"))
        assertTrue(db.syncStateDao.get("alice")!!.backupRestored)
    }

    @Test
    fun anOfflineRestoreDoesNotBlockTheGate() = runBlocking {
        gateway.readOutcome = BackupRead.Offline
        syncer.syncIfDirty()
        assertFalse(gate.isBlocked("alice"))
    }

    @Test
    fun restoreOfRowsWithoutAClientSessionIdDoesNotDuplicateThem() = runBlocking {
        val legacy = doc("ignored").copy(key = "L5555", clientSessionId = null, startTime = 5_555)
        putRemote("alice", legacy)

        syncer.syncIfDirty()
        // the same document is merged again (for example after the restore flag was lost)
        db.openHelper.writableDatabase.execSQL("UPDATE sync_state SET backupRestored = 0 WHERE ownerUid = 'alice'")
        syncer.syncIfDirty()

        assertEquals(1, allRows("alice").size)
    }

    @Test
    fun accountsRestoreIndependently() = runBlocking {
        putRemote("alice", doc("a"))
        putRemote("bob", doc("b"))

        syncer.syncIfDirty()
        assertEquals(listOf<Any?>("a"), allRows("alice").map { it[0] })
        assertEquals(0, allRows("bob").size)

        owner.signIn("bob")
        syncer.syncIfDirty()
        assertEquals(listOf<Any?>("b"), allRows("bob").map { it[0] })
    }

    // ── Restore and the leaderboard offset ──────────────────────────────────

    private suspend fun baseline(uid: String, offset: Long) {
        db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = false, lastSyncedAt = 0, lastError = null))
        db.syncStateDao.setBaseline(uid, offset)
    }

    @Test
    fun existingBaselineIsReducedByRestoredLiveSeconds() = runBlocking {
        baseline("alice", 7_200)
        putRemote("alice", doc("a", seconds = 3_600), doc("b", seconds = 600, deletedAt = 1, updatedAt = 6_000))

        syncer.syncIfDirty()

        assertEquals("only live restored seconds were inside the offset", 3_600L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
    }

    @Test
    fun theOffsetNeverGoesBelowZero() = runBlocking {
        baseline("alice", 100)
        putRemote("alice", doc("a", seconds = 3_600))

        syncer.syncIfDirty()

        assertEquals(0L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
    }

    @Test
    fun aFreshInstallBaselineIsComputedAfterTheRestoreSoNothingIsCountedTwice() = runBlocking {
        putRemote("alice", doc("a", seconds = 3_600), doc("b", seconds = 3_600))
        val board = BoardFake()
        board.cloud["allTime"] = 7_200L
        val date = FakeCurrentDate(today)
        val leaderboard = LeaderboardSyncer(db, owner, repo, date, board, timeoutMs = 300, nowMs = { 1_000L }, backupGate = gate)

        syncer.syncIfDirty()                        // restore first ...
        val result = leaderboard.syncIfDirty()      // ... then the leaderboard

        assertEquals(SyncResult.Synced, result)
        assertEquals("history is restored, so no extra offset", 0L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
        assertEquals(7_200L, board.cloud["allTime"])
        assertTrue("the board never went above or below the cloud total", board.writes.all { w -> w.all { it.period != LeaderboardPeriod.ALL_TIME || it.totalSeconds == 7_200L } })
    }

    @Test
    fun anAccountWithOnlyLeaderboardTimeKeepsItAsAnOffsetAfterRestore() = runBlocking {
        // the cloud has 18 h on the board but no sessions were ever backed up (the pre-backup past)
        val board = BoardFake()
        board.cloud["allTime"] = 64_800L
        val date = FakeCurrentDate(today)
        val leaderboard = LeaderboardSyncer(db, owner, repo, date, board, timeoutMs = 300, nowMs = { 1_000L }, backupGate = gate)
        add("alice", "new", seconds = 600)

        syncer.syncIfDirty()
        db.syncStateDao.markDirty("alice")
        leaderboard.syncIfDirty()

        assertEquals(64_200L, db.syncStateDao.get("alice")!!.cloudOffsetSeconds)
        assertEquals(64_800L, board.cloud["allTime"])
    }


    // ── Review fixes: bad rows, offline, slow restore, Auto Backup ─────────────

    private suspend fun addRaw(uid: String, id: String, category: String = "DSA", seconds: Int = 600, note: String = "", date: String = "2026-10-09") =
        db.sessionDao.insertSession(
            StudySession(
                category = category, durationSeconds = seconds, startTime = id.hashCode().toLong().let { if (it < 0) -it else it } + 1,
                endTime = 2_000_000_000L, note = note, date = date, ownerUid = uid, clientSessionId = id, segmentIndex = 0, zoneId = "UTC"
            )
        )

    @Test
    fun aRowThatCanNeverMeetTheRulesIsSkippedNotRetriedForever() = runBlocking {
        restored("alice")
        addRaw("alice", "good1"); addRaw("alice", "bad", category = ""); addRaw("alice", "good2")

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals(setOf("good1_0", "good2_0"), gateway.sessions["alice"]!!.keys)
        assertEquals("the unfixable row leaves the queue instead of blocking it", 0, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun oversizedValuesAreClampedBeforeUpload() = runBlocking {
        restored("alice")
        addRaw("alice", "big", seconds = 43_230, note = "n".repeat(600), category = "c".repeat(30))

        syncer.syncIfDirty()

        val doc = gateway.sessions["alice"]!!.values.single()
        assertEquals(43_200, doc.durationSeconds)
        assertEquals(500, doc.note.length)
        assertEquals(20, doc.category.length)
    }

    @Test
    fun oneRefusedDocumentDoesNotBlockTheRestOfTheBackup() = runBlocking {
        restored("alice")
        repeat(10) { addRaw("alice", "s$it") }
        gateway.deniedKeys += "s4_0"

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertEquals(9, gateway.sessions["alice"]!!.size)
        assertFalse(gateway.sessions["alice"]!!.containsKey("s4_0"))
        assertEquals("the refused row is dropped from the queue", 0, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun everythingRefusedKeepsEveryRowQueued() = runBlocking {
        restored("alice")
        repeat(10) { addRaw("alice", "s$it") }
        gateway.writeOutcome = GatewayWrite.Denied

        assertEquals(SyncResult.Failed("PERMISSION_DENIED"), syncer.syncIfDirty())
        assertEquals("a global refusal (rules not deployed) must not discard anything", 10, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun failuresAreRecordedForSupport() = runBlocking {
        restored("alice")
        addRaw("alice", "one")
        gateway.writeOutcome = GatewayWrite.Denied

        syncer.syncIfDirty()

        assertEquals("BACKUP_PERMISSION_DENIED", db.syncStateDao.get("alice")!!.lastError)
    }

    @Test
    fun nothingIsQueuedInTheCloudLibraryWhileOffline() = runBlocking {
        restored("alice")
        addRaw("alice", "one")
        online = false

        assertEquals(SyncResult.Offline, syncer.syncIfDirty())

        assertTrue("no write may be queued by the cloud library while offline", gateway.sessionWrites.isEmpty())
        assertEquals(0, gateway.fetches)
        assertEquals(1, db.sessionDao.dirtyCount("alice"))
    }

    @Test
    fun aSlowButWorkingRestoreIsNotCutOffByTheWriteTimeout() = runBlocking {
        putRemote("alice", doc("a"))
        gateway.fetchDelayMs = 700          // longer than the 300 ms write timeout, shorter than the restore's

        assertEquals(SyncResult.Synced, syncer.syncIfDirty())

        assertTrue(db.syncStateDao.get("alice")!!.backupRestored)
    }

    @Test
    fun anAutoBackedUpRestoredFlagWithoutTheInstallMarkerStillMergesTheCloud() = runBlocking {
        // Android's own backup brought the Room file (flag = 1) to a new phone; the marker is not part of it.
        restored("alice")
        marker.clear()
        putRemote("alice", doc("from-the-cloud", note = "written after the Android backup"))

        syncer.syncIfDirty()

        assertEquals(1, gateway.fetches)
        assertEquals("written after the Android backup", repo.getAllSessions().first().single().note)
        assertTrue(marker.isSet("alice"))
    }

    @Test
    fun tooManyCustomSubjectsAreTrimmedToWhatTheRulesAllow() = runBlocking {
        restored("alice")
        repeat(60) { repo.addCategory("subject-number-%02d-padding".format(it).take(20)) }

        syncer.syncIfDirty()

        val uploaded = gateway.settings["alice"]!!.customCategories.joinToString("\n")
        assertTrue("was ${uploaded.length}", uploaded.length <= 1050)
        assertTrue(gateway.settings["alice"]!!.customCategories.isNotEmpty())
    }

    // ── Accounts ────────────────────────────────────────────────────────────

    @Test
    fun accountsAreIsolated() = runBlocking {
        restored("alice"); restored("bob")
        add("alice", "a1")
        add("bob", "b1")

        syncer.syncIfDirty()
        assertEquals(setOf("alice"), gateway.sessions.keys)
        assertEquals(1, db.sessionDao.dirtyCount("bob"))

        owner.signIn("bob")
        syncer.syncIfDirty()
        assertEquals(setOf("alice", "bob"), gateway.sessions.keys)
        assertEquals(1, gateway.sessions["bob"]!!.size)
        assertEquals(1, gateway.sessions["alice"]!!.size)
    }

    @Test
    fun notSignedInDoesNothing() = runBlocking {
        owner.signIn(null)
        assertEquals(SyncResult.NotSignedIn, syncer.syncIfDirty())
        assertTrue(gateway.sessionWrites.isEmpty())
    }
}
