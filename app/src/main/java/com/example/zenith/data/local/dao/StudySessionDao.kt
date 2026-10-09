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

    // Delete one of an account's sessions by id
    @Query("DELETE FROM study_sessions WHERE id = :sessionId AND ownerUid = :ownerUid")
    suspend fun deleteSession(ownerUid: String, sessionId: Int)

    // ── Reads — Flow based (auto-update UI on data change) ───────────────

    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid ORDER BY startTime DESC")
    fun getAllSessions(ownerUid: String): Flow<List<StudySession>>

    // Sessions for a specific date string e.g. "2024-01-15"
    @Query("SELECT * FROM study_sessions WHERE ownerUid = :ownerUid AND date = :date ORDER BY startTime DESC")
    fun getSessionsByDate(ownerUid: String, date: String): Flow<List<StudySession>>

    // SUM returns null if no rows match — COALESCE turns that into 0
    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE ownerUid = :ownerUid AND date = :date")
    fun getTotalSecondsForDate(ownerUid: String, date: String): Flow<Int>

    // Total seconds between two date strings (inclusive)
    @Query("""
        SELECT COALESCE(SUM(durationSeconds), 0)
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND date >= :startDate AND date <= :endDate
    """)
    fun getTotalSecondsForWeek(ownerUid: String, startDate: String, endDate: String): Flow<Int>

    // Total seconds per category for a date — for the subject breakdown
    @Query("""
        SELECT category, COALESCE(SUM(durationSeconds), 0) as total
        FROM study_sessions
        WHERE ownerUid = :ownerUid AND date = :date
        GROUP BY category
    """)
    fun getCategoryBreakdownForDate(ownerUid: String, date: String): Flow<List<CategoryTotal>>

    // All distinct dates that have sessions — used for streak calculation
    @Query("SELECT DISTINCT date FROM study_sessions WHERE ownerUid = :ownerUid ORDER BY date DESC")
    fun getAllStudyDates(ownerUid: String): Flow<List<String>>

    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE ownerUid = :ownerUid")
    fun getTotalSecondsAllTime(ownerUid: String): Flow<Int>

    // All-time totals per category
    @Query("""
        SELECT category, COALESCE(SUM(durationSeconds), 0) as total
        FROM study_sessions
        WHERE ownerUid = :ownerUid
        GROUP BY category
        ORDER BY total DESC
    """)
    fun getAllCategoryTotals(ownerUid: String): Flow<List<CategoryTotal>>

    // ── Legacy (unassigned) sessions ─────────────────────────────────────

    @Query("""
        SELECT COUNT(*) AS sessions, COALESCE(SUM(durationSeconds), 0) AS seconds
        FROM study_sessions WHERE ownerUid = ''
    """)
    fun legacySessionStats(): Flow<LegacySessionStats>

    // Assign every unassigned session to one account. Returns how many moved.
    @Query("UPDATE study_sessions SET ownerUid = :ownerUid WHERE ownerUid = ''")
    suspend fun claimUnassigned(ownerUid: String): Int

    @Query("DELETE FROM study_sessions WHERE ownerUid = ''")
    suspend fun deleteUnassigned(): Int
}

// Result of GROUP BY category queries.
data class CategoryTotal(
    val category: String,
    val total: Int
)

data class LegacySessionStats(
    val sessions: Int,
    val seconds: Int
)
