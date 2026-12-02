package com.example.zenith.data.remote

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.ActiveInterval
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.DailyGoal
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.local.prefs.AchievementSeenStore
import com.example.zenith.data.remote.account.AccountAuth
import com.example.zenith.data.remote.account.AccountCloudGateway
import com.example.zenith.data.remote.account.AccountDeleter
import com.example.zenith.data.remote.account.AuthStep
import com.example.zenith.data.remote.account.CloudDeletion
import com.example.zenith.data.remote.account.DeletionResult
import com.example.zenith.testutil.FakeOwner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

// Play requires in-app account deletion that removes the account AND its data. The order is:
// sign in again (proof it is the owner, and it avoids a half-finished delete), cloud data, the
// Firebase account, and only then this phone. Any earlier failure leaves everything as it was.
class AccountDeleterTest {

    private val log = mutableListOf<String>()

    private inner class FakeAuth : AccountAuth {
        var reauth: AuthStep = AuthStep.Ok
        var delete: AuthStep = AuthStep.Ok
        override suspend fun reauthenticate(activityContext: Context): AuthStep { log += "reauth"; return reauth }
        override suspend fun deleteUser(): AuthStep { log += "authDelete"; return delete }
    }

    private inner class FakeCloud : AccountCloudGateway {
        var outcome: CloudDeletion = CloudDeletion.Ok
        val uids = mutableListOf<String>()
        override suspend fun deleteAll(uid: String): CloudDeletion { log += "cloud"; uids += uid; return outcome }
    }

    private class FakeSeenStore : AchievementSeenStore {
        val sets = mutableMapOf<String, Set<String>>()
        override fun seen(uid: String): Flow<Set<String>?> = MutableStateFlow(sets[uid])
        override suspend fun save(uid: String, ids: Set<String>) { sets[uid] = ids }
        override suspend fun clear(uid: String) { log?.invoke("seenClear"); sets.remove(uid) }
        var log: ((String) -> Unit)? = null
    }

    private class FakeMarker : com.example.zenith.data.remote.backup.RestoreMarker {
        val set = mutableSetOf("alice", "bob")
        override fun isSet(uid: String) = uid in set
        override fun set(uid: String) { set += uid }
        override fun clear(uid: String) { set -= uid }
    }

    private lateinit var db: AppDatabase
    private lateinit var owner: FakeOwner
    private lateinit var auth: FakeAuth
    private lateinit var cloud: FakeCloud
    private lateinit var seen: FakeSeenStore
    private lateinit var marker: FakeMarker
    private lateinit var deleter: AccountDeleter
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        owner = FakeOwner("alice")
        auth = FakeAuth(); cloud = FakeCloud(); seen = FakeSeenStore(); marker = FakeMarker()
        seen.log = { log += it }
        seen.sets["alice"] = setOf("hours_1"); seen.sets["bob"] = setOf("hours_1")
        deleter = AccountDeleter(db, owner, auth, cloud, seen, marker)

        for (uid in listOf("alice", "bob", "")) {
            db.sessionDao.insertSession(StudySession(category = "DSA", durationSeconds = 600, startTime = 1, endTime = 2, date = "2026-10-01", ownerUid = uid, clientSessionId = if (uid == "") null else "c-$uid"))
        }
        for (uid in listOf("alice", "bob")) {
            db.categoryDao.insertCategory(Category(name = "Art", ownerUid = uid))
            db.dailyGoalDao.upsert(DailyGoal(uid, 90))
            db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = true, lastSyncedAt = 5, lastError = null))
        }
    }

    @After
    fun tearDown() = db.close()

    private fun count(table: String, uid: String): Int =
        db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table WHERE ownerUid = '$uid'").use { it.moveToFirst(); it.getInt(0) }

    private fun everythingOf(uid: String) =
        listOf("study_sessions", "categories", "daily_goals", "sync_state").sumOf { count(it, uid) }

    @Test
    fun theOrderIsSignInAgainThenCloudThenAccountThenThisPhone() = runBlocking {
        val result = deleter.delete(context)

        assertEquals(DeletionResult.Success, result)
        assertEquals(listOf("reauth", "cloud", "authDelete", "seenClear"), log)
        assertEquals(listOf("alice"), cloud.uids)
    }

    @Test
    fun onlyTheDeletedAccountsDataIsWipedFromThisPhone() = runBlocking {
        deleter.delete(context)

        assertEquals(0, everythingOf("alice"))
        assertEquals("another account on this phone is untouched", 4, everythingOf("bob"))
        assertEquals("pre-account data waiting to be claimed is untouched", 1, count("study_sessions", ""))
    }

    @Test
    fun recordsKeptOutsideRoomAreClearedForThatAccountOnly() = runBlocking {
        deleter.delete(context)

        assertNull(seen.sets["alice"]); assertEquals(setOf("hours_1"), seen.sets["bob"])
        assertFalse(marker.isSet("alice")); assertTrue(marker.isSet("bob"))
    }

    @Test
    fun aRunningSessionOfThatAccountIsRemoved() = runBlocking {
        db.activeSessionDao.upsert(ActiveSession(clientSessionId = "run", ownerUid = "alice", category = "DSA", state = ActiveSession.STATE_PAUSED, zoneId = "UTC",
            startWallMs = 1, accumulatedActiveMs = 5, lastResumeElapsedRealtimeMs = 1, lastResumeWallMs = 1, bootCount = 1, lastHeartbeatWallMs = 1, updatedAt = 1))
        db.activeSessionDao.insertInterval(ActiveInterval(clientSessionId = "run", startWallMs = 1, endWallMs = 2))

        deleter.delete(context)

        assertNull(db.activeSessionDao.get())
        assertTrue(db.activeSessionDao.getIntervals("run").isEmpty())
    }

    @Test
    fun someoneElsesRunningSessionIsLeftAlone() = runBlocking {
        db.activeSessionDao.upsert(ActiveSession(clientSessionId = "run", ownerUid = "bob", category = "DSA", state = ActiveSession.STATE_PAUSED, zoneId = "UTC",
            startWallMs = 1, accumulatedActiveMs = 5, lastResumeElapsedRealtimeMs = 1, lastResumeWallMs = 1, bootCount = 1, lastHeartbeatWallMs = 1, updatedAt = 1))

        deleter.delete(context)

        assertEquals("bob", db.activeSessionDao.get()!!.ownerUid)
    }

    // ── Failures leave everything as it was ─────────────────────────────────

    private fun assertNothingTouched() {
        assertEquals(4, everythingOf("alice"))
        assertEquals(setOf("hours_1"), seen.sets["alice"])
        assertTrue(marker.isSet("alice"))
    }

    @Test
    fun aCancelledSignInDeletesNothing() = runBlocking {
        auth.reauth = AuthStep.Cancelled

        assertEquals(DeletionResult.Cancelled, deleter.delete(context))

        assertEquals(listOf("reauth"), log)
        assertNothingTouched()
    }

    @Test
    fun signingInAsAnotherGoogleAccountIsRefused() = runBlocking {
        auth.reauth = AuthStep.Failed("ACCOUNT_MISMATCH")

        assertEquals(DeletionResult.Failed("SIGN_IN", "ACCOUNT_MISMATCH"), deleter.delete(context))

        assertEquals(listOf("reauth"), log)
        assertNothingTouched()
    }

    @Test
    fun offlineAtSignInDeletesNothing() = runBlocking {
        auth.reauth = AuthStep.Offline
        assertEquals(DeletionResult.Offline, deleter.delete(context))
        assertNothingTouched()
    }

    @Test
    fun offlineCloudDeletionKeepsTheFirebaseAccountAndThePhoneData() = runBlocking {
        cloud.outcome = CloudDeletion.Offline

        assertEquals(DeletionResult.Offline, deleter.delete(context))

        assertEquals(listOf("reauth", "cloud"), log)
        assertNothingTouched()
    }

    @Test
    fun aRefusedCloudDeletionKeepsEverything() = runBlocking {
        cloud.outcome = CloudDeletion.Denied
        assertEquals(DeletionResult.Failed("CLOUD", "PERMISSION_DENIED"), deleter.delete(context))
        assertNothingTouched()
    }

    @Test
    fun ifTheAccountCannotBeDeletedThePhoneDataIsKeptSoTheUserCanRetry() = runBlocking {
        auth.delete = AuthStep.Failed("NETWORK")

        assertEquals(DeletionResult.Failed("ACCOUNT", "NETWORK"), deleter.delete(context))

        assertEquals(listOf("reauth", "cloud", "authDelete"), log)
        assertNothingTouched()
    }

    @Test
    fun signedOutDoesNothing() = runBlocking {
        owner.signIn(null)
        assertEquals(DeletionResult.NotSignedIn, deleter.delete(context))
        assertTrue(log.isEmpty())
    }
}
