package com.example.zenith.data.local.dao

import androidx.room.*
import com.example.zenith.data.local.entity.Category
import kotlinx.coroutines.flow.Flow

// Categories are per account: every query takes the owner's UID. Rows with ownerUid = ''
// are legacy rows from before accounts existed and are only touched by the legacy* queries.

@Dao
interface CategoryDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: Category)

    // Deletes only if the category belongs to this account.
    @Query("DELETE FROM categories WHERE id = :id AND ownerUid = :ownerUid")
    suspend fun deleteCategory(ownerUid: String, id: Int)

    // Built-ins first, then the account's own, oldest first
    @Query("""
        SELECT * FROM categories
        WHERE ownerUid = :ownerUid
        ORDER BY isDefault DESC, createdAt ASC
    """)
    fun getAllCategories(ownerUid: String): Flow<List<Category>>

    // The account's own subjects (not the built-ins), oldest first: what the cloud copy keeps.
    @Query("SELECT name FROM categories WHERE ownerUid = :ownerUid AND isDefault = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun customNames(ownerUid: String): List<String>

    @Query("SELECT COUNT(*) FROM categories WHERE ownerUid = :ownerUid AND LOWER(name) = LOWER(:name)")
    suspend fun countByName(ownerUid: String, name: String): Int

    // Removes repeated names inside ONE account, keeping the oldest row.
    @Query("""
        DELETE FROM categories
        WHERE ownerUid = :ownerUid AND id NOT IN (
            SELECT MIN(id) FROM categories WHERE ownerUid = :ownerUid GROUP BY LOWER(name)
        )
    """)
    suspend fun deleteDuplicates(ownerUid: String)

    @Query("DELETE FROM categories WHERE ownerUid = :ownerUid")
    suspend fun deleteAllForOwner(ownerUid: String)

    // ── Legacy rows (ownerUid = '') ─────────────────────────────────────

    @Query("SELECT COUNT(*) FROM categories WHERE ownerUid = '' AND isDefault = 0")
    fun legacyCustomCategoryCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM categories WHERE ownerUid = '' AND isDefault = 0")
    suspend fun legacyCustomCategoryCountOnce(): Int

    // Move legacy custom categories to the claiming account; a name the account already has is skipped.
    @Query("UPDATE OR IGNORE categories SET ownerUid = :ownerUid WHERE ownerUid = '' AND isDefault = 0")
    suspend fun claimLegacyCustom(ownerUid: String): Int

    @Query("DELETE FROM categories WHERE ownerUid = ''")
    suspend fun deleteLegacy()

    // Built-ins now live per account, so legacy shared built-ins are obsolete.
    @Query("DELETE FROM categories WHERE ownerUid = '' AND isDefault = 1")
    suspend fun deleteLegacyBuiltIns()
}
