package com.example.zenith.data.repository

import com.example.zenith.data.local.dao.CategoryDao
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.dao.StudySessionDao
import com.example.zenith.data.local.database.DEFAULT_CATEGORIES
import com.example.zenith.data.local.entity.StudySession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import com.example.zenith.data.local.entity.Category


// ─────────────────────────────────────────────────────────────────────────────
// StudyRepository — the single source of truth for study data
//
// The repository sits between the DAO (database) and the ViewModel (UI).
// Its job is to:
//   1. Abstract where data comes from (local DB today, cloud tomorrow)
//   2. Handle any data transformation before it reaches the ViewModel
//   3. Keep the ViewModel clean — no database logic leaks into UI layer
//
// @Inject constructor — Hilt sees this and knows how to create the repo
// automatically. Because DatabaseModule provides StudySessionDao as a
// singleton, Hilt injects the same instance everywhere.
//
// What you'll learn:
//   • Repository pattern — why it exists and what problem it solves
//   • @Inject constructor — how Hilt knows what to create
//   • Delegating to DAO — repo keeps it thin, DAO does the SQL
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class StudyRepository @Inject constructor(
    private val sessionDao: StudySessionDao,
    private val categoryDao: CategoryDao
) {

    // ── Date formatter ────────────────────────────────────────────────────
    // yyyy-MM-dd gives us sortable date strings e.g. "2024-01-15"
    // Sortable is important — our SQL queries use >= and <= on date strings
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    // Today's date string — used as default for inserts and queries
    private fun today(): String = LocalDate.now().format(dateFormatter)

    // ── Write ─────────────────────────────────────────────────────────────

    suspend fun saveSession(
        category: String,
        durationSeconds: Int,
        startTime: Long,
        endTime: Long,
        note: String = ""
    ) {
        // Only save sessions longer than 10 seconds — avoids accidental taps
        if (durationSeconds < 10) return

        val session = StudySession(
            category        = category,
            durationSeconds = durationSeconds,
            startTime       = startTime,
            endTime         = endTime,
            note            = note,
            date            = today()
        )
        sessionDao.insertSession(session)
    }

    // ── Read — flows ──────────────────────────────────────────────────────

    fun getTodaySeconds(): Flow<Int> =
        sessionDao.getTotalSecondsForDate(today())

    fun getWeekSeconds(): Flow<Int> {
        val now       = LocalDate.now()
        // Monday of current week as start
        val monday    = now.minusDays(now.dayOfWeek.value.toLong() - 1)
        val startDate = monday.format(dateFormatter)
        val endDate   = today()
        return sessionDao.getTotalSecondsForWeek(startDate, endDate)
    }

    fun getMonthSeconds(): Flow<Int> {
        val now        = LocalDate.now()
        val startDate  = now.withDayOfMonth(1).format(dateFormatter)
        val endDate    = today()
        return sessionDao.getTotalSecondsForWeek(startDate, endDate)
        // reuses the same SQL query — between two dates
    }

    fun getTodayCategoryBreakdown(): Flow<List<CategoryTotal>> =
        sessionDao.getCategoryBreakdownForDate(today())

    fun getAllStudyDates(): Flow<List<String>> =
        sessionDao.getAllStudyDates()

    fun getAllSessions(): Flow<List<StudySession>> =
        sessionDao.getAllSessions()

    fun getTotalSecondsAllTime(): Flow<Int> =
        sessionDao.getTotalSecondsAllTime()

    // ── Streak calculation ─────────────────────────────────────────────────
    // Not a Flow — called once when needed, returns a plain Int.
    // Takes the list of study dates and counts consecutive days ending today.
    fun calculateStreak(studyDates: List<String>): Int {
        if (studyDates.isEmpty()) return 0

        val dates = studyDates
            .map { LocalDate.parse(it, dateFormatter) }
            .sortedDescending()     // newest first

        var streak  = 0
        var current = LocalDate.now()

        for (date in dates) {
            when {
                // Date matches the day we're checking — streak continues
                date == current -> {
                    streak++
                    current = current.minusDays(1)  // check previous day next
                }
                // Gap found — streak is broken
                else -> break
            }
        }

        return streak
    }

    // ── Category methods ──────────────────────────────────────────────────

    fun getAllCategories(): Flow<List<Category>> =
        categoryDao.getAllCategories()

    suspend fun addCategory(name: String): AddCategoryResult {
        val trimmed = name.trim()

        // Validation
        if (trimmed.isEmpty()) return AddCategoryResult.EmptyName
        if (trimmed.length > 20) return AddCategoryResult.TooLong
        if (categoryDao.countByName(trimmed) > 0) return AddCategoryResult.Duplicate

        categoryDao.insertCategory(
            Category(name = trimmed, isDefault = false)
        )
        return AddCategoryResult.Success
    }

    suspend fun deleteCategory(category: Category) {
        categoryDao.deleteCategory(category)
    }

    // Seed default categories — called from ViewModel on first launch
    suspend fun seedDefaultCategories() {
        // Clean up any existing duplicate entries (e.g. from previous app versions)
        categoryDao.deleteDuplicates()

        DEFAULT_CATEGORIES.forEach { name ->
            if (categoryDao.countByName(name) == 0) {
                categoryDao.insertCategory(
                    Category(
                        name      = name,
                        isDefault = true,
                        createdAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }


    // All-time category totals — used by ProfileViewModel
    fun getTodaySessions(): Flow<List<StudySession>> =
        sessionDao.getSessionsByDate(today())

    // All-time category totals — used by ProfileViewModel & Achievements
    fun getAllCategoryTotals(): Flow<List<CategoryTotal>> =
        sessionDao.getAllCategoryTotals()
}

// Result type for adding a category — cleaner than throwing exceptions
sealed class AddCategoryResult {
    data object Success   : AddCategoryResult()
    data object EmptyName : AddCategoryResult()
    data object TooLong   : AddCategoryResult()
    data object Duplicate : AddCategoryResult()
}