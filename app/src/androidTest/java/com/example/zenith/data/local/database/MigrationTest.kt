package com.example.zenith.data.local.database

import android.content.ContentValues
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

class MigrationTest {

    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    private fun SupportSQLiteDatabase.insertLegacySession(category: String, seconds: Int, date: String) {
        execSQL(
            "INSERT INTO study_sessions (category, durationSeconds, startTime, endTime, note, date) " +
                "VALUES (?, ?, ?, ?, '', ?)",
            arrayOf<Any>(category, seconds, 1_000L, 2_000L, date)
        )
    }

    private fun SupportSQLiteDatabase.insertLegacyCategory(name: String, isDefault: Int) {
        execSQL(
            "INSERT INTO categories (name, isDefault, createdAt) VALUES (?, ?, 5)",
            arrayOf<Any>(name, isDefault)
        )
    }

    private fun createV3WithData() {
        helper.createDatabase(dbName, 3).use { db ->
            db.insertLegacySession("DSA", 600, "2026-10-01")
            db.insertLegacySession("OS", 1200, "2026-10-02")
            db.insertLegacyCategory("DSA", 1)
            db.insertLegacyCategory("MyCustom", 0)
        }
    }

    @Test
    fun migration3to4_preservesSessionsAndLeavesThemUnowned() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        db.query(
            "SELECT category, durationSeconds, date, ownerUid, clientSessionId, segmentIndex, zoneId, interrupted " +
                "FROM study_sessions ORDER BY id"
        ).use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals("DSA", c.getString(0))
            assertEquals(600, c.getInt(1))
            assertEquals("2026-10-01", c.getString(2))
            assertEquals("", c.getString(3))          // unassigned until the user claims it
            assertTrue(c.isNull(4))                   // legacy rows have no client session id
            assertEquals(0, c.getInt(5))
            assertEquals("", c.getString(6))
            assertEquals(0, c.getInt(7))
            c.moveToNext()
            assertEquals("OS", c.getString(0))
            assertEquals(1200, c.getInt(1))
        }
    }

    @Test
    fun migration3to4_preservesCategoriesAndMarksThemShared() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        db.query("SELECT name, isDefault, createdAt, ownerUid FROM categories ORDER BY id").use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals("DSA", c.getString(0))
            assertEquals(1, c.getInt(1))
            assertEquals(5L, c.getLong(2))
            assertEquals("", c.getString(3))
            c.moveToNext()
            assertEquals("MyCustom", c.getString(0))
            assertEquals(0, c.getInt(1))
            assertEquals("", c.getString(3))
        }
    }

    @Test
    fun migration3to4_customCategoryNamesAreUniquePerOwnerNotGlobally() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        fun insertCategory(owner: String, name: String) = db.insert(
            "categories",
            SQLiteDatabase.CONFLICT_NONE,
            ContentValues().apply {
                put("name", name); put("isDefault", 0); put("createdAt", 1L); put("ownerUid", owner)
            }
        )

        insertCategory("alice", "Physics")
        insertCategory("bob", "Physics") // same name, different account: allowed
        try {
            insertCategory("alice", "Physics")
            fail("duplicate name for the same owner must be rejected")
        } catch (expected: SQLiteConstraintException) {
        }
    }

    @Test
    fun migration3to4_sessionSegmentsCannotBeSavedTwice() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        fun insertSegment(clientId: String?, index: Int) = db.insert(
            "study_sessions",
            SQLiteDatabase.CONFLICT_NONE,
            ContentValues().apply {
                put("category", "DSA"); put("durationSeconds", 60); put("startTime", 1L)
                put("endTime", 2L); put("note", ""); put("date", "2026-10-03")
                put("ownerUid", "alice"); put("zoneId", "Asia/Kolkata"); put("segmentIndex", index)
                put("interrupted", 0)
                if (clientId != null) put("clientSessionId", clientId)
            }
        )

        insertSegment("sess-1", 0)
        insertSegment("sess-1", 1)        // next-day segment of the same session: allowed
        insertSegment(null, 0)            // rows without a client id never conflict
        insertSegment(null, 0)
        try {
            insertSegment("sess-1", 0)
            fail("the same segment of the same session must not be insertable twice")
        } catch (expected: SQLiteConstraintException) {
        }
    }

    @Test
    fun migration3to4_createsActiveSessionAndSyncTables() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)

        db.execSQL(
            "INSERT INTO active_session (id, clientSessionId, ownerUid, category, state, zoneId, startWallMs, " +
                "accumulatedActiveMs, lastResumeElapsedRealtimeMs, lastResumeWallMs, bootCount, " +
                "lastHeartbeatWallMs, updatedAt) VALUES (1, 'c', 'u', 'DSA', 'RUNNING', 'UTC', 1, 0, 2, 3, 7, 4, 5)"
        )
        db.execSQL("INSERT INTO active_interval (clientSessionId, startWallMs, endWallMs) VALUES ('c', 1, 2)")
        db.execSQL("INSERT INTO sync_state (ownerUid, dirty, lastSyncedAt, lastError) VALUES ('u', 1, 0, NULL)")

        db.query("SELECT COUNT(*) FROM active_session").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM active_interval").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.query("SELECT dirty, lastError FROM sync_state").use {
            it.moveToFirst(); assertEquals(1, it.getInt(0)); assertTrue(it.isNull(1))
        }
    }

    @Test
    fun migratedDatabaseOpensWithRoomAndExistingDaoQueriesStillWork() {
        createV3WithData()
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val room = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
            .build()
        try {
            runBlocking {
                assertEquals(1800, room.sessionDao.getTotalSecondsAllTime("").first())
                assertEquals(600, room.sessionDao.getTotalSecondsForDate("", "2026-10-01").first())
                assertEquals(listOf("DSA", "MyCustom"), room.categoryDao.getAllCategories("").first().map { it.name })
            }
        } finally {
            room.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun legacyNullClientSessionIdReadsBackAsNull() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 4, true, MIGRATION_3_4)
        db.query("SELECT clientSessionId FROM study_sessions LIMIT 1").use {
            it.moveToFirst(); assertNull(it.getString(0))
        }
    }

    @Test
    fun migration4to5_addsSyncColumnsAndKeepsExistingRows() {
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL("INSERT INTO sync_state (ownerUid, dirty, lastSyncedAt, lastError) VALUES ('alice', 1, 42, 'OFFLINE')")
            db.execSQL("INSERT INTO sync_state (ownerUid, dirty, lastSyncedAt, lastError) VALUES ('bob', 0, 7, NULL)")
            db.execSQL(
                "INSERT INTO study_sessions (category, durationSeconds, startTime, endTime, note, date, ownerUid, segmentIndex, zoneId, interrupted) " +
                    "VALUES ('DSA', 600, 1, 2, '', '2026-10-01', 'alice', 0, 'UTC', 0)"
            )
        }
        val db = helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_4_5)

        db.query("SELECT ownerUid, dirty, lastSyncedAt, lastError, cloudOffsetSeconds, baselineKnown, allowDecrease FROM sync_state ORDER BY ownerUid").use { c ->
            assertEquals(2, c.count)
            c.moveToFirst()
            assertEquals("alice", c.getString(0)); assertEquals(1, c.getInt(1)); assertEquals(42L, c.getLong(2))
            assertEquals("OFFLINE", c.getString(3))
            assertEquals(0L, c.getLong(4)); assertEquals(0, c.getInt(5)); assertEquals(0, c.getInt(6))
            c.moveToNext()
            assertEquals("bob", c.getString(0)); assertEquals(0, c.getInt(1)); assertTrue(c.isNull(3))
        }
        db.query("SELECT COUNT(*), SUM(durationSeconds) FROM study_sessions").use {
            it.moveToFirst(); assertEquals(1, it.getInt(0)); assertEquals(600, it.getInt(1))
        }
    }

    @Test
    fun migration5to6_addsDeletedAtKeepsSessionsAndCreatesGoalsTable() {
        helper.createDatabase(dbName, 5).use { db ->
            db.execSQL(
                "INSERT INTO study_sessions (category, durationSeconds, startTime, endTime, note, date, ownerUid, segmentIndex, zoneId, interrupted) " +
                    "VALUES ('DSA', 600, 1, 2, 'kept', '2026-10-01', 'alice', 0, 'UTC', 0)"
            )
        }
        val db = helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6)

        db.query("SELECT category, durationSeconds, note, ownerUid, deletedAt FROM study_sessions").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("DSA", c.getString(0)); assertEquals(600, c.getInt(1))
            assertEquals("kept", c.getString(2)); assertEquals("alice", c.getString(3))
            assertTrue("existing sessions must not be treated as deleted", c.isNull(4))
        }
        db.execSQL("INSERT INTO daily_goals (ownerUid, minutes) VALUES ('alice', 90)")
        db.query("SELECT minutes FROM daily_goals WHERE ownerUid = 'alice'").use {
            it.moveToFirst(); assertEquals(90, it.getInt(0))
        }
    }

    @Test
    fun migration6to7_addsBackupColumnsAndMarksExistingSessionsDirty() {
        helper.createDatabase(dbName, 6).use { db ->
            db.execSQL(
                "INSERT INTO study_sessions (category, durationSeconds, startTime, endTime, note, date, ownerUid, segmentIndex, zoneId, interrupted) " +
                    "VALUES ('DSA', 600, 1, 2, 'kept', '2026-10-01', 'alice', 0, 'UTC', 0)"
            )
            db.execSQL("INSERT INTO sync_state (ownerUid, dirty, lastSyncedAt, lastError) VALUES ('alice', 0, 5, NULL)")
        }
        val db = helper.runMigrationsAndValidate(dbName, 7, true, MIGRATION_6_7)

        db.query("SELECT category, durationSeconds, note, updatedAt, syncedAt FROM study_sessions").use { c ->
            assertEquals(1, c.count)
            c.moveToFirst()
            assertEquals("DSA", c.getString(0)); assertEquals(600, c.getInt(1)); assertEquals("kept", c.getString(2))
            assertTrue("existing sessions must be queued for the first backup", c.getLong(3) > 0L)
            assertEquals(0L, c.getLong(4))
        }
        db.query("SELECT lastSyncedAt, backupRestored, settingsHash FROM sync_state").use { c ->
            c.moveToFirst()
            assertEquals(5L, c.getLong(0)); assertEquals(0, c.getInt(1)); assertEquals("", c.getString(2))
        }
    }

    @Test
    fun migrationChain3to6_keepsLegacySessionsAndCategories() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
        db.query("SELECT COUNT(*), SUM(durationSeconds) FROM study_sessions WHERE deletedAt IS NULL").use {
            it.moveToFirst(); assertEquals(2, it.getInt(0)); assertEquals(1800, it.getInt(1))
        }
    }

    @Test
    fun migrationChain3to5_keepsLegacySessionsAndCategories() {
        createV3WithData()
        val db = helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_3_4, MIGRATION_4_5)

        db.query("SELECT COUNT(*), SUM(durationSeconds), MIN(ownerUid), MAX(ownerUid) FROM study_sessions").use {
            it.moveToFirst()
            assertEquals(2, it.getInt(0)); assertEquals(1800, it.getInt(1))
            assertEquals("", it.getString(2)); assertEquals("", it.getString(3))
        }
        db.query("SELECT COUNT(*) FROM categories").use { it.moveToFirst(); assertEquals(2, it.getInt(0)) }
        db.execSQL("INSERT INTO sync_state (ownerUid, dirty, lastSyncedAt, lastError) VALUES ('u', 1, 0, NULL)")
        db.query("SELECT cloudOffsetSeconds, baselineKnown, allowDecrease FROM sync_state").use {
            it.moveToFirst(); assertEquals(0L, it.getLong(0)); assertEquals(0, it.getInt(1)); assertEquals(0, it.getInt(2))
        }
    }
}
