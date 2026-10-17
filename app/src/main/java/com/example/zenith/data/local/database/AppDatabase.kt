package com.example.zenith.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.zenith.data.local.dao.ActiveSessionDao
import com.example.zenith.data.local.dao.CategoryDao
import com.example.zenith.data.local.dao.SyncStateDao
import com.example.zenith.data.local.dao.DailyGoalDao
import com.example.zenith.data.local.entity.DailyGoal
import com.example.zenith.data.local.entity.ActiveInterval
import com.example.zenith.data.local.entity.ActiveSession
import com.example.zenith.data.local.entity.Category
import com.example.zenith.data.local.entity.SyncState
import com.example.zenith.data.local.dao.StudySessionDao
import com.example.zenith.data.local.entity.StudySession

// ─────────────────────────────────────────────────────────────────────────────
// AppDatabase — the single Room database for Zenith
//
// @Database registers this class as a Room database.
//   entities  — all table classes (we only have one for now)
//   version   — increment this when you change the schema
//   exportSchema — false for now, true when you want migration history files
//
// It extends RoomDatabase — Room generates the implementation at compile time.
//
// abstract val sessionDao — Room generates this too. You never implement it.
//
// What you'll learn:
//   • @Database — how Room knows what tables exist
//   • abstract DAO properties — Room provides the implementation
//   • Why this is a singleton — one database connection for the whole app
// ─────────────────────────────────────────────────────────────────────────────

@Database(
    entities  = [
        StudySession::class,
        Category::class,
        ActiveSession::class,
        ActiveInterval::class,
        SyncState::class,
        DailyGoal::class
    ],
    version   = 6,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract val sessionDao: StudySessionDao
    abstract val categoryDao: CategoryDao
    abstract val activeSessionDao: ActiveSessionDao
    abstract val syncStateDao: SyncStateDao
    abstract val dailyGoalDao: DailyGoalDao
}