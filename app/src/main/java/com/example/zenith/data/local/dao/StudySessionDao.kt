package com.example.zenith.data.local.dao

import androidx.room.*
import com.example.zenith.data.local.entity.StudySession
import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────────────────────
// StudySessionDao — Data Access Object
//
// Every read is scoped by ownerUid so one account can never see another's sessions.
// Sessions with ownerUid = '' predate accounts ("unassigned"); they are returned only by
// the explicit legacy* functions and are never visible through the normal queries.
//
// Return types: suspend fun = one-shot disk operation; Flow = re-emits when the table changes.
// ─────────────────────────────────────────────────────────────────────────────

@Dao
interface StudySessionDao {

    // ── Writes ────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySession)

    // Day-segments of a finished session. A segment already stored for the same
    // (clientSessionId, segmentIndex) is skipped, so replaying a finalize cannot duplicate it.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSegmentsIgnoringDuplicates(sessions: List<StudySession>)

    // ── Soft delete / restore / edit ──────────────────────────────────────
    // A logical session is every row sharing a clientSessionId; rows without one (recorded before
    // schema v4) are addressed by id. All of these are scoped to the owner and return the number
    // of rows changed, so 0 means "not yours / not found / already in that state".

    @Query("UPDATE study_sessions SET deletedAt = :nowMs, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND clientSessionId = :clientSessionId")
    suspend fun softDeleteByClientSession(ownerUid: String, clientSessionId: String, nowMs: Long): Int

    @Query("UPDATE study_sessions SET deletedAt = :nowMs, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND id = :id")
    suspend fun softDeleteById(ownerUid: String, id: Int, nowMs: Long): Int

    @Query("UPDATE study_sessions SET deletedAt = NULL, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NOT NULL AND clientSessionId = :clientSessionId")
    suspend fun restoreByClientSession(ownerUid: String, clientSessionId: String, nowMs: Long): Int

    @Query("UPDATE study_sessions SET deletedAt = NULL, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NOT NULL AND id = :id")
    suspend fun restoreById(ownerUid: String, id: Int, nowMs: Long): Int

    @Query("UPDATE study_sessions SET category = :category, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND clientSessionId = :clientSessionId")
    suspend fun updateCategoryByClientSession(ownerUid: String, clientSessionId: String, category: String, nowMs: Long): Int

    @Query("UPDATE study_sessions SET category = :category, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND id = :id")
    suspend fun updateCategoryById(ownerUid: String, id: Int, category: String, nowMs: Long): Int

    @Query("UPDATE study_sessions SET note = :note, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND clientSessionId = :clientSessionId")
    suspend fun updateNoteByClientSession(ownerUid: String, clientSessionId: String, note: String, nowMs: Long): Int

    @Query("UPDATE study_sessions SET note = :note, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND id = :id")
    suspend fun updateNoteById(ownerUid: String, id: Int, note: String, nowMs: Long): Int

    // ── Reads — Flow based (auto-update UI on data change) ───────────────

    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND deletedAt IS NULL ORDER BY startTime DESC")
    fun getAllSessions(ownerUid: String): Flow<List<StudySession>>

    // Sessions for a specific date string e.g. "2024-01-15"
    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND date = :date ORDER BY startTime DESC")
    fun getSessionsByDate(ownerUid: String, date: String): Flow<List<StudySession>>

    // SUM returns null if no rows match — COALESCE turns that into 0
    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND date = :date")
    fun getTotalSecondsForDate(ownerUid: String, date: String): Flow<Int>

    // Total seconds between two date strings (inclusive)
    @Query("""
        SELECT COALESCE(SUM(durationSeconds), 0)
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND date >= :startDate AND date <= :endDate
    """)
    fun getTotalSecondsForWeek(ownerUid: String, startDate: String, endDate: String): Flow<Int>

    // Total seconds per category for a date — for the subject breakdown
    @Query("""
        SELECT category, COALESCE(SUM(durationSeconds), 0) as total
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND deletedAt IS NULL AND date = :date
        GROUP BY category
    """)
    fun getCategoryBreakdownForDate(ownerUid: String, date: String): Flow<List<CategoryTotal>>

    // Seconds studied per day — for goal streaks
    @Query("""
        SELECT date, COALESCE(SUM(durationSeconds), 0) AS total
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND deletedAt IS NULL
        GROUP BY date
    """)
    fun getDailyTotals(ownerUid: String): Flow<List<DayTotal>>

    // All distinct dates that have sessions — used for streak calculation
    @Query("SELECT DISTINCT date FROM study_sessions WHERE ownerUid = :ownerUid AND deletedAt IS NULL ORDER BY date DESC")
    fun getAllStudyDates(ownerUid: String): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE ownerUid = :ownerUid AND deletedAt IS NULL")
    fun getTotalSecondsAllTime(ownerUid: String): Flow<Int>

    // All-time totals per category
    @Query("""
        SELECT category, COALESCE(SUM(durationSeconds), 0) as total
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND deletedAt IS NULL
        GROUP BY category
        ORDER BY total DESC
    """)
    fun getAllCategoryTotals(ownerUid: String): Flow<List<CategoryTotal>>


    // ── Cloud backup (Part 6) ─────────────────────────────────────────────
    // A row is dirty when updatedAt > syncedAt. Legacy rows (ownerUid = '') are never returned.

    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND updatedAt > syncedAt ORDER BY updatedAt ASC, id ASC LIMIT :limit")
    suspend fun dirtyRows(ownerUid: String, limit: Int): List<StudySession>

    @Query("SELECT COUNT(*) FROM study_sessions WHERE ownerUid = :ownerUid AND updatedAt > syncedAt")
    suspend fun dirtyCount(ownerUid: String): Int

    // Records WHICH version reached the cloud: a row edited meanwhile has a larger updatedAt and stays dirty.
    @Query("UPDATE study_sessions SET syncedAt = :uploadedUpdatedAt WHERE id = :id AND syncedAt < :uploadedUpdatedAt")
    suspend fun markSynced(id: Int, uploadedUpdatedAt: Long)

    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND clientSessionId = :clientSessionId AND segmentIndex = :segmentIndex")
    suspend fun findByClientKey(ownerUid: String, clientSessionId: String, segmentIndex: Int): StudySession?

    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND clientSessionId IS NULL AND startTime = :startTime")
    suspend fun findLegacyByStart(ownerUid: String, startTime: Long): StudySession?

    // A session brought back from the cloud. IGNORE keeps an existing row (same unique key) untouched.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRestored(session: StudySession): Long

    // Takes the cloud's version of the editable fields; the row is clean afterwards (syncedAt = updatedAt).
    @Query("UPDATE study_sessions SET category = :category, note = :note, deletedAt = :deletedAt, updatedAt = :updatedAt, syncedAt = :updatedAt WHERE id = :id")
    suspend fun applyRemote(id: Int, category: String, note: String, deletedAt: Long?, updatedAt: Long)

    // Account deletion: every session of this account (legacy rows with ownerUid = '' are never touched).
    @Query("DELETE FROM study_sessions WHERE ownerUid = :ownerUid")
    suspend fun deleteAllForOwner(ownerUid: String): Int

    // ── Legacy (unassigned) sessions ─────────────────────────────────────

    @Query("""
        SELECT COUNT(*) AS sessions, COALESCE(SUM(durationSeconds), 0) AS seconds
        FROM study_sessions WHERE ownerUid = ''
    """)
    fun legacySessionStats(): Flow<LegacySessionStats>

    // Assign every unassigned session to one account. Returns how many moved.
    @Query("UPDATE study_sessions SET ownerUid = :ownerUid, updatedAt = MAX(:nowMs, updatedAt + 1, syncedAt + 1) WHERE ownerUid = ''")
    suspend fun claimUnassigned(ownerUid: String, nowMs: Long): Int

    @Query("DELETE FROM study_sessions WHERE ownerUid = ''")
    suspend fun deleteUnassigned(): Int
}

// Result of GROUP BY category queries.
data class CategoryTotal(
    val category: String,
    val total: Int
)

data class DayTotal(
    val date: String,
    val total: Int
)

data class LegacySessionStats(
    val sessions: Int,
    val seconds: Int
)
