package com.example.zenith.data.local.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.entity.SyncState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

// The flag the unlock dialog waits on: null (no row) -> false (restore pending) -> true (merged).
class BackupRestoredFlowTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java).build()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun unlockGateWaitsForRestore() = runBlocking {
        assertNull(db.syncStateDao.observeBackupRestored("alice").first())

        db.syncStateDao.insertIfAbsent(SyncState("alice", dirty = false, lastSyncedAt = 0, lastError = null))
        assertEquals(false, db.syncStateDao.observeBackupRestored("alice").first())

        db.syncStateDao.setBackupRestored("alice")
        assertEquals(true, db.syncStateDao.observeBackupRestored("alice").first())
        assertEquals("another account is unaffected", null, db.syncStateDao.observeBackupRestored("bob").first())
    }
}
