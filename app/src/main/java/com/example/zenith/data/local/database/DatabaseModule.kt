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
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)   // ← handles existing installs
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