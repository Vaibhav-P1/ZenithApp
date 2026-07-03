package com.example.zenith.data.local.dao

import androidx.room.*
import com.example.zenith.data.local.entity.StudySession
import kotlinx.coroutines.flow.Flow

// ─────────────────────────────────────────────────────────────────────────────
// StudySessionDao — Data Access Object
//
// A DAO is the interface between your Kotlin code and the SQL database.
// You define what you want to do in Kotlin, Room generates the SQL.
//
// Key return types:
//   • suspend fun    → one-shot operation, runs in a coroutine
//   • Flow<T>        → stream that emits a new value every time the
//                      database changes. Your UI stays in sync automatically.
//
// What you'll learn:
//   • @Dao / @Insert / @Query — Room annotations
//   • Flow — reactive stream from database to UI
//   • suspend — marks a function as a coroutine (can be paused/resumed)
// ─────────────────────────────────────────────────────────────────────────────

@Dao
interface StudySessionDao {

    // ── Writes ────────────────────────────────────────────────────────────

    // Insert a new session — suspend because it's a disk write
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySession)

    // Delete a session by id
    @Query("DELETE FROM study_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Int)

    // ── Reads — Flow based (auto-update UI on data change) ───────────────

    // All sessions ever, newest first
    @Query("SELECT * FROM study_sessions ORDER BY startTime DESC")
    fun getAllSessions(): Flow<List<StudySession>>

    // Sessions for a specific date string e.g. "2024-01-15"
    @Query("SELECT * FROM study_sessions WHERE date = :date ORDER BY startTime DESC")
    fun getSessionsByDate(date: String): Flow<List<StudySession>>

    // Total seconds studied on a specific date
    // SUM returns null if no rows match — so we use COALESCE to return 0
    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions WHERE date = :date")
    fun getTotalSecondsForDate(date: String): Flow<Int>

    // Total seconds this week — between two date strings
    @Query("""
        SELECT COALESCE(SUM(durationSeconds), 0) 
        FROM study_sessions 
        WHERE date >= :startDate AND date <= :endDate
    """)
    fun getTotalSecondsForWeek(startDate: String, endDate: String): Flow<Int>

    // Total seconds per category for a date — for the subject breakdown
    @Query("""
        SELECT category, COALESCE(SUM(durationSeconds), 0) as total
        FROM study_sessions 
        WHERE date = :date
        GROUP BY category
    """)
    fun getCategoryBreakdownForDate(date: String): Flow<List<CategoryTotal>>

    // All distinct dates that have sessions — used for streak calculation
    @Query("SELECT DISTINCT date FROM study_sessions ORDER BY date DESC")
    fun getAllStudyDates(): Flow<List<String>>

    // Total seconds studied for all time
    @Query("SELECT COALESCE(SUM(durationSeconds), 0) FROM study_sessions")
    fun getTotalSecondsAllTime(): Flow<Int>

    // All-time totals per category
    @Query("""
    SELECT category, COALESCE(SUM(durationSeconds), 0) as total
    FROM study_sessions
    GROUP BY category
    ORDER BY total DESC
""")
    fun getAllCategoryTotals(): Flow<List<CategoryTotal>>
}

// ── Helper data class ─────────────────────────────────────────────────────────
// Room can map query results to data classes too — not just entities.
// This one captures the result of the GROUP BY category query above.

data class CategoryTotal(
    val category: String,
    val total: Int
)