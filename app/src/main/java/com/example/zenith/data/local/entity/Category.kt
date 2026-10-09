package com.example.zenith.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ─────────────────────────────────────────────────────────────────────────────
// Category — Room entity for user-defined study categories
//
// name      — indexed as UNIQUE to prevent duplicate subject entries
// isDefault — prevents accidental deletion of seeded categories
//             (user can still delete them, but we warn them)
// createdAt — used to sort user categories below defaults
// ─────────────────────────────────────────────────────────────────────────────

@Entity(
    tableName = "categories",
    indices = [Index(value = ["ownerUid", "name"], unique = true)]
)
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val name: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    // Empty = shared built-in category. A Firebase UID = custom category private to that account.
    @ColumnInfo(defaultValue = "''")
    val ownerUid: String = ""
)