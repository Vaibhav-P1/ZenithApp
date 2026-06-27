package com.example.zenith.data.local.database

import android.content.Context
import androidx.room.Room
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
            "zenith_database"       // filename on disk
        ).build()
    }

    @Provides
    @Singleton
    fun provideSessionDao(database: AppDatabase): StudySessionDao {
        return database.sessionDao
    }
}