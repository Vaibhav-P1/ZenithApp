package com.example.zenith.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────────────────────
// Category — Room entity for user-defined study categories
//
// isDefault — prevents accidental deletion of seeded categories
//             (user can still delete them, but we warn them)
// createdAt — used to sort user categories below defaults
// ─────────────────────────────────────────────────────────────────────────────

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)