package com.example.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────────────────────
// StudySession — the core data entity stored in Room
//
// @Entity tells Room this class maps to a database table.
// The table name will be "study_sessions".
//
// @PrimaryKey(autoGenerate = true) means Room assigns a unique id
// to every row automatically — we never set it manually.
//
// Every property here becomes a column in the table.
//
// What you'll learn:
//   • @Entity / @PrimaryKey — how Room maps Kotlin classes to SQL tables
//   • autoGenerate — Room handles id assignment
//   • Default values — Kotlin lets columns have sensible defaults
// ─────────────────────────────────────────────────────────────────────────────

@Entity(tableName = "study_sessions")
data class StudySession(

    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,

    // Category name e.g. "DSA", "Android"
    val category: String,

    // Duration in seconds — what the timer counted
    val durationSeconds: Int,

    // Unix timestamp (milliseconds) of when session started
    // System.currentTimeMillis() gives us this
    val startTime: Long,

    // Unix timestamp of when session ended
    val endTime: Long,

    // Optional note the user can add — empty string by default
    val note: String = "",

    // Date string in "yyyy-MM-dd" format for easy daily grouping
    // e.g. "2024-01-15"
    val date: String
)