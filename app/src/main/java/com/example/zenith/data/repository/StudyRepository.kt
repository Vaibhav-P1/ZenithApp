package com.example.zenith.data.repository

import androidx.room.withTransaction
import com.example.zenith.data.local.dao.CategoryDao
import com.example.zenith.data.local.dao.CategoryTotal
import com.example.zenith.data.local.dao.StudySessionDao
import com.example.zenith.data.local.database.AppDatabase
import com.example.zenith.data.local.database.DEFAULT_CATEGORIES
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.StudySession
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.domain.time.CurrentDate
import com.example.zenith.domain.time.PeriodKeys
import com.example.zenith.domain.time.StreakCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// StudyRepository — the single source of truth for study data
//
// Everything here is scoped to the signed-in account (CurrentOwner). Flows re-query when the
// account changes, and a signed-out app sees nothing. Sessions with ownerUid = '' predate
// accounts: they stay hidden until the user explicitly claims or discards them
// (claimLegacyData / discardLegacyData).
// ─────────────────────────────────────────────────────────────────────────────

@Singleton
class StudyRepository @Inject constructor(
    private val db: AppDatabase,
    private val owner: CurrentOwner,
    private val currentDate: CurrentDate
) {
    private val sessionDao: StudySessionDao get() = db.sessionDao
    private val categoryDao: CategoryDao get() = db.categoryDao

    // yyyy-MM-dd gives sortable date strings e.g. "2024-01-15"
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    // Signed out maps to a key that matches no row (not even legacy rows, which use '').
    private val ownerKey: Flow<String> = owner.uid.map { it ?: SIGNED_OUT }.distinctUntilChanged()

    /** The current local date; emits again at midnight (see CurrentDate). */
    val today: Flow<LocalDate> = currentDate.today

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> scoped(query: (String) -> Flow<T>): Flow<T> = ownerKey.flatMapLatest(query)

    // Like scoped(), but also re-queries when the calendar day changes.
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> scopedToday(query: (uid: String, today: LocalDate) -> Flow<T>): Flow<T> =
        combine(ownerKey, currentDate.today) { uid, day -> uid to day }
            .flatMapLatest { (uid, day) -> query(uid, day) }

    private fun LocalDate.key(): String = format(dateFormatter)

    // ── Read — flows ──────────────────────────────────────────────────────

    fun getTodaySeconds(): Flow<Int> =
        scopedToday { uid, day -> sessionDao.getTotalSecondsForDate(uid, day.key()) }

    fun getWeekSeconds(): Flow<Int> =
        scopedToday { uid, day ->
            sessionDao.getTotalSecondsForWeek(uid, PeriodKeys.weekStart(day).key(), day.key())
        }

    // same SQL as the week query: sum between two dates
    fun getMonthSeconds(): Flow<Int> =
        scopedToday { uid, day ->
            sessionDao.getTotalSecondsForWeek(uid, day.withDayOfMonth(1).key(), day.key())
        }

    fun getTodayCategoryBreakdown(): Flow<List<CategoryTotal>> =
        scopedToday { uid, day -> sessionDao.getCategoryBreakdownForDate(uid, day.key()) }

    fun getTodaySessions(): Flow<List<StudySession>> =
        scopedToday { uid, day -> sessionDao.getSessionsByDate(uid, day.key()) }

    fun getAllStudyDates(): Flow<List<String>> = scoped { sessionDao.getAllStudyDates(it) }

    fun getAllSessions(): Flow<List<StudySession>> = scoped { sessionDao.getAllSessions(it) }

    fun getTotalSecondsAllTime(): Flow<Int> = scoped { sessionDao.getTotalSecondsAllTime(it) }

    // All-time category totals — used by ProfileViewModel & Achievements
    fun getAllCategoryTotals(): Flow<List<CategoryTotal>> = scoped { sessionDao.getAllCategoryTotals(it) }

    // ── Streak calculation ─────────────────────────────────────────────────
    // Consecutive study days ending today, or yesterday if the user has not studied yet today
    // (see StreakCalculator). currentStreak() also updates when the day changes, so a streak
    // that has just expired is not still shown the next morning.
    fun currentStreak(): Flow<Int> =
        combine(getAllStudyDates(), currentDate.today) { dates, day ->
            StreakCalculator.current(dates.map { LocalDate.parse(it, dateFormatter) }, day)
        }.distinctUntilChanged()

    fun calculateStreak(studyDates: List<String>): Int =
        StreakCalculator.current(
            studyDates.map { LocalDate.parse(it, dateFormatter) },
            currentDate.now()
        )

    // ── Category methods ──────────────────────────────────────────────────

    fun getAllCategories(): Flow<List<Category>> = scoped { categoryDao.getAllCategories(it) }

    suspend fun addCategory(name: String): AddCategoryResult {
        val uid = owner.currentUid() ?: return AddCategoryResult.NotSignedIn
        val trimmed = name.trim()

        if (trimmed.isEmpty()) return AddCategoryResult.EmptyName
        if (trimmed.length > 20) return AddCategoryResult.TooLong
        if (categoryDao.countByName(uid, trimmed) > 0) return AddCategoryResult.Duplicate

        categoryDao.insertCategory(Category(name = trimmed, isDefault = false, ownerUid = uid))
        return AddCategoryResult.Success
    }

    suspend fun deleteCategory(category: Category) {
        val uid = owner.currentUid() ?: return
        categoryDao.deleteCategory(uid, category.id)
    }

    // Gives the signed-in account its own copy of the built-in categories. Safe to call on
    // every launch: it only adds what is missing and cleans repeats inside this account.
    suspend fun seedDefaultCategories() {
        val uid = owner.currentUid() ?: return
        categoryDao.deleteLegacyBuiltIns()
        categoryDao.deleteDuplicates(uid)

        DEFAULT_CATEGORIES.forEach { name ->
            if (categoryDao.countByName(uid, name) == 0) {
                categoryDao.insertCategory(
                    Category(
                        name      = name,
                        isDefault = true,
                        createdAt = System.currentTimeMillis(),
                        ownerUid  = uid
                    )
                )
            }
        }
    }

    // ── Legacy (pre-account) data ─────────────────────────────────────────

    /** Sessions and custom categories recorded before accounts existed. Hidden until claimed. */
    fun legacyData(): Flow<LegacyData> = combine(
        sessionDao.legacySessionStats(),
        categoryDao.legacyCustomCategoryCount()
    ) { stats, customCategories -> LegacyData(stats.sessions, stats.seconds, customCategories) }

    /**
     * Assigns all legacy data to the signed-in account, in one transaction. Only an explicit
     * user action should call this. Returns null when signed out.
     */
    suspend fun claimLegacyData(): LegacyOutcome? {
        val uid = owner.currentUid() ?: return null
        return db.withTransaction {
            val sessions = sessionDao.claimUnassigned(uid)
            val categories = categoryDao.claimLegacyCustom(uid)
            categoryDao.deleteLegacy()   // built-ins and name clashes that were not moved
            if (sessions > 0) {
                db.syncStateDao.insertIfAbsent(SyncState(uid, dirty = false, lastSyncedAt = 0L, lastError = null))
                db.syncStateDao.markDirty(uid)
            }
            LegacyOutcome(sessions, categories)
        }
    }

    /** Permanently deletes legacy data. Only an explicit, confirmed user action may call this. */
    suspend fun discardLegacyData(): LegacyOutcome? {
        owner.currentUid() ?: return null
        return db.withTransaction {
            val categories = categoryDao.legacyCustomCategoryCountOnce()
            val sessions = sessionDao.deleteUnassigned()
            categoryDao.deleteLegacy()
            LegacyOutcome(sessions, categories)
        }
    }

    companion object {
        private const val SIGNED_OUT = "\u0000signed-out"
    }
}

data class LegacyData(val sessions: Int, val seconds: Int, val customCategories: Int) {
    val isEmpty: Boolean get() = sessions == 0 && customCategories == 0
}

data class LegacyOutcome(val sessions: Int, val categories: Int)

// Result type for adding a category — cleaner than throwing exceptions
sealed class AddCategoryResult {
    data object Success     : AddCategoryResult()
    data object EmptyName   : AddCategoryResult()
    data object TooLong     : AddCategoryResult()
    data object Duplicate   : AddCategoryResult()
    data object NotSignedIn : AddCategoryResult()
}
