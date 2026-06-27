package com.example.zenith.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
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
    entities  = [StudySession::class],
    version   = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    // Room generates the actual implementation of this DAO
    abstract val sessionDao: StudySessionDao
}