package com.example.zenith.data.local.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.zenith.data.local.dao.CategoryDao
import com.example.zenith.data.local.dao.StudySessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

// ─────────────────────────────────────────────────────────────────────────────
// DatabaseModule — tells Hilt how to create the database and DAO
//
// @Module — this class provides dependencies (things Hilt can inject)
// @InstallIn(SingletonComponent) — these live as long as the app does
//
// Without this, Hilt doesn't know how to build AppDatabase when something
// asks for it via @Inject. This module is the instruction manual.
//
// What you'll learn:
//   • @Module / @Provides — how Hilt dependency injection works
//   • @Singleton — only one instance created for the app lifetime
//   • Room.databaseBuilder — the correct way to build a Room database
// ─────────────────────────────────────────────────────────────────────────────

// ─────────────────────────────────────────────────────────────────────────────
// DatabaseModule — updated with migration and category DAO
//
// MIGRATION_1_2: Creates the categories table on existing installs.
// Without this, upgrading from version 1 would crash with
// "no such table: categories".
//
// What you'll learn:
//   • Room migrations — how to safely alter database schema
//   • Migration object — runs SQL to bring old schema to new schema
//   • Seeding — inserting default data after migration
// ─────────────────────────────────────────────────────────────────────────────

// Migration from version 1 to 2 — adds categories table
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""
            CREATE TABLE IF NOT EXISTS categories (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                isDefault INTEGER NOT NULL DEFAULT 0,
                createdAt INTEGER NOT NULL DEFAULT 0
            )
        """)
    }
}

// Migration from version 2 to 3 — cleans up duplicate categories and adds unique index on name
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("""
            DELETE FROM categories WHERE id NOT IN (
                SELECT MIN(id) FROM categories GROUP BY LOWER(name)
            )
        """)
        database.execSQL("""
            CREATE UNIQUE INDEX IF NOT EXISTS index_categories_name ON categories(name)
        """)
    }
}

// Migration from version 3 to 4 — account ownership, session segments, durable timer state.
// study_sessions is purely additive: existing rows become "unassigned" (ownerUid = '').
// categories is rebuilt so name uniqueness is per owner instead of global; every existing
// category stays shared (ownerUid = ''). No rows are deleted.
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN ownerUid TEXT NOT NULL DEFAULT ''")
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN clientSessionId TEXT")
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN segmentIndex INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN zoneId TEXT NOT NULL DEFAULT ''")
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN interrupted INTEGER NOT NULL DEFAULT 0")
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_study_sessions_clientSessionId_segmentIndex " +
                "ON study_sessions (clientSessionId, segmentIndex)"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_study_sessions_ownerUid_date ON study_sessions (ownerUid, date)"
        )

        database.execSQL(
            "CREATE TABLE categories_new (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "name TEXT NOT NULL, isDefault INTEGER NOT NULL, createdAt INTEGER NOT NULL, " +
                "ownerUid TEXT NOT NULL DEFAULT '')"
        )
        database.execSQL(
            "INSERT INTO categories_new (id, name, isDefault, createdAt, ownerUid) " +
                "SELECT id, name, isDefault, createdAt, '' FROM categories"
        )
        database.execSQL("DROP TABLE categories")
        database.execSQL("ALTER TABLE categories_new RENAME TO categories")
        database.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_categories_ownerUid_name ON categories (ownerUid, name)"
        )

        database.execSQL(
            "CREATE TABLE IF NOT EXISTS active_session (" +
                "id INTEGER NOT NULL, clientSessionId TEXT NOT NULL, ownerUid TEXT NOT NULL, " +
                "category TEXT NOT NULL, state TEXT NOT NULL, zoneId TEXT NOT NULL, " +
                "startWallMs INTEGER NOT NULL, accumulatedActiveMs INTEGER NOT NULL, " +
                "lastResumeElapsedRealtimeMs INTEGER NOT NULL, lastResumeWallMs INTEGER NOT NULL, " +
                "bootCount INTEGER NOT NULL, lastHeartbeatWallMs INTEGER NOT NULL, " +
                "updatedAt INTEGER NOT NULL, PRIMARY KEY(id))"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS active_interval (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, clientSessionId TEXT NOT NULL, " +
                "startWallMs INTEGER NOT NULL, endWallMs INTEGER NOT NULL)"
        )
        database.execSQL(
            "CREATE INDEX IF NOT EXISTS index_active_interval_clientSessionId ON active_interval (clientSessionId)"
        )
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS sync_state (" +
                "ownerUid TEXT NOT NULL, dirty INTEGER NOT NULL, lastSyncedAt INTEGER NOT NULL, " +
                "lastError TEXT, PRIMARY KEY(ownerUid))"
        )
    }
}

// Migration from version 4 to 5 — leaderboard sync bookkeeping. Purely additive: three new
// columns on sync_state, every existing row keeps its values and gets the defaults.
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE sync_state ADD COLUMN cloudOffsetSeconds INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE sync_state ADD COLUMN baselineKnown INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE sync_state ADD COLUMN allowDecrease INTEGER NOT NULL DEFAULT 0")
    }
}

// Migration from version 5 to 6 — session history and daily goals. Purely additive: study_sessions
// gains a nullable deletedAt (null = live, so every existing session stays visible) and a new
// daily_goals table is created. No rows are changed or deleted.
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN deletedAt INTEGER")
        database.execSQL(
            "CREATE TABLE IF NOT EXISTS daily_goals (" +
                "ownerUid TEXT NOT NULL, minutes INTEGER NOT NULL, PRIMARY KEY(ownerUid))"
        )
    }
}

// Migration from version 6 to 7 — cloud backup bookkeeping. Purely additive. Every existing session
// gets updatedAt = now with syncedAt = 0, so the first backup uploads all of them; sync_state gains
// the "backup restored" flag and the settings hash.
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(database: SupportSQLiteDatabase) {
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE study_sessions ADD COLUMN syncedAt INTEGER NOT NULL DEFAULT 0")
        database.execSQL("UPDATE study_sessions SET updatedAt = (strftime('%s', 'now') * 1000)")
        database.execSQL("ALTER TABLE sync_state ADD COLUMN backupRestored INTEGER NOT NULL DEFAULT 0")
        database.execSQL("ALTER TABLE sync_state ADD COLUMN settingsHash TEXT NOT NULL DEFAULT ''")
    }
}

// Default categories seeded on first launch
val DEFAULT_CATEGORIES = listOf(
    "DSA",
    "Dev",
    "CSE Core",
    "OS",
    "CN",
    "DBMS",
    "Aptitude"
)

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "zenith_database"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)   // ← handles existing installs
            .build()
    }

    @Provides
    @Singleton
    fun provideSessionDao(database: AppDatabase): StudySessionDao =
        database.sessionDao

    @Provides
    @Singleton
    fun provideCategoryDao(database: AppDatabase): CategoryDao =
        database.categoryDao
}